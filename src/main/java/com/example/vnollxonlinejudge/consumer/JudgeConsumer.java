package com.example.vnollxonlinejudge.consumer;

import com.example.vnollxonlinejudge.judge.JudgeRequest;
import com.example.vnollxonlinejudge.judge.JudgeStatusDescriber;
import com.example.vnollxonlinejudge.judge.JudgeSupport;
import com.example.vnollxonlinejudge.judge.engine.JudgeEngine;
import com.example.vnollxonlinejudge.model.entity.JudgeInfo;
import com.example.vnollxonlinejudge.model.entity.Problem;
import com.example.vnollxonlinejudge.model.result.RunResult;
import com.example.vnollxonlinejudge.service.ProblemService;
import com.example.vnollxonlinejudge.service.SubmissionService;
import com.example.vnollxonlinejudge.websocket.JudgeWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.retry.RetryContext;
import org.springframework.retry.support.RetrySynchronizationManager;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;


@Component
public class JudgeConsumer {
    private static final Logger logger = LoggerFactory.getLogger(JudgeConsumer.class);
    /** 面向用户的判题失败文案；内部异常只记服务端日志，不写库、不下发。 */
    private static final String JUDGE_ERROR_DESCRIPTION = "评测服务内部异常，请稍后重试或联系管理员。";

    private final ObjectMapper objectMapper;
    private final SubmissionService submissionService;
    private final JudgeEngine judgeEngine;
    private final JudgeWebSocketHandler judgeWebSocketHandler;
    private final ProblemService problemService;

    @Autowired
    public JudgeConsumer(
            ObjectMapper objectMapper,
            SubmissionService submissionService,
            JudgeEngine judgeEngine,
            JudgeWebSocketHandler judgeWebSocketHandler,
            ProblemService problemService
    ){
        this.objectMapper=objectMapper;
        this.submissionService=submissionService;
        this.judgeEngine=judgeEngine;
        this.judgeWebSocketHandler = judgeWebSocketHandler;
        this.problemService = problemService;
    }
    @RabbitListener(queues = "submissionQueue", containerFactory = "judgeListenerContainerFactory")
    public void handleSubmission(Message message)  {
        JudgeInfo judgeInfo = null;
        try {
            judgeInfo = objectMapper.readValue(message.getBody(), JudgeInfo.class);
            handle(judgeInfo, Boolean.TRUE.equals(message.getMessageProperties().isRedelivered()));
        } catch (DataAccessException e) {
            // 数据库瞬时故障不能直接 ack：交给监听器的有限重试，耗尽后进入死信队列
            logger.error("处理评测消息遇到数据库异常，交由重试/死信处理: snowflakeId={}",
                    judgeInfo != null ? judgeInfo.getSnowflakeId() : null, e);
            throw e;
        } catch (Exception e) {
            logger.error("处理评测消息失败: snowflakeId={}",
                    judgeInfo != null ? judgeInfo.getSnowflakeId() : null, e);
            if (judgeInfo != null) {
                // 评测服务失败：把仍在等待/评测中的提交标记为“判题错误”
                markJudgeError(judgeInfo);
            }
            // 业务失败不重投，避免毒消息无限循环；失败状态已经落库
        }
    }

    private void handle(JudgeInfo judgeInfo, boolean redelivered) {
        logger.info("Received message from judgeQueue");
        logger.info("Processing submission: snowflakeId={}, userId={}", judgeInfo.getSnowflakeId(), judgeInfo.getUserId());

        // 原子地切换为“评测中”：重复投递且已出最终结果的消息直接跳过，避免重复评测。
        // 数据库异常重试时状态可能已是“评测中”，允许重试继续处理。
        RetryContext retryContext = RetrySynchronizationManager.getContext();
        boolean retrying = retryContext != null && retryContext.getRetryCount() > 0;
        if (!submissionService.tryMarkJudging(judgeInfo.getSnowflakeId(), redelivered || retrying)) {
            logger.info("提交已不在等待/评测中状态，跳过重复消息: snowflakeId={}", judgeInfo.getSnowflakeId());
            return;
        }
        sendUpdate(judgeInfo, "评测中", null, null, null, null, null);

        Problem problem = problemService.getById(judgeInfo.getProblemId());

        boolean oiSettlement = Boolean.TRUE.equals(judgeInfo.getOiSettlement());
        boolean ioi = Boolean.TRUE.equals(judgeInfo.getIoi());
        JudgeRequest req = new JudgeRequest();
        req.setSubmissionId(judgeInfo.getSnowflakeId());
        req.setProblemId(judgeInfo.getProblemId());
        req.setLanguage(judgeInfo.getLanguage());
        req.setCode(judgeInfo.getCode());
        req.setTimeLimit(judgeInfo.getTime());
        req.setMemoryLimit(judgeInfo.getMemory());
        // OI/IOI 按通过的测试点累计计分，必须跑完全部测试点；ACM 保持失败即停
        req.setCountAllTests(oiSettlement || ioi);
        if (problem != null) {
            req.setJudgeMode(problem.getJudgeMode());
            req.setCheckerFile(problem.getCheckerFile());
            req.setFloatTolerance(problem.getFloatTolerance());
            Integer version = problem.getVersion();
            req.setDataVersion(version != null ? String.valueOf(version) : "1");
        } else {
            req.setDataVersion("1");
        }
        RunResult result = judgeEngine.runJudge(req);
        // 获取错误信息（如果有）
        String errorInfo = null;
        String actualOutput = null;
        if (result.getFiles() != null) {
            if (result.getFiles().getStderr() != null) {
                errorInfo = result.getFiles().getStderr();
            }
            if (result.getFiles().getStdout() != null) {
                actualOutput = result.getFiles().getStdout();
            }
        }
        boolean competition = judgeInfo.getCompetitionId() != null && judgeInfo.getCompetitionId() != 0;
        // OI 赛后结算、IOI 实时提交都需要保留 passCount/testCount 用于计分；ACM 比赛继续隐藏判题细节
        boolean hideJudgeDetail = competition && !oiSettlement && !ioi;
        String storedError = hideJudgeDetail ? null : errorInfo;
        Integer storedPass = hideJudgeDetail ? null : result.getPassCount();
        Integer storedTest = hideJudgeDetail ? null : result.getTestCount();
        // 失败用例的输入 / 期望输出 / 用户实际输出：仅非比赛、非 AC 时随 WebSocket 推送给前端，不入库
        String pushCaseInput = null;
        String pushCaseExpected = null;
        String pushActualOutput = null;
        if (!competition && !"答案正确".equals(result.getStatus())) {
            pushCaseInput = result.getCaseInput();
            pushCaseExpected = result.getCaseExpected();
            pushActualOutput = truncate(actualOutput, JudgeSupport.CASE_DETAIL_MAX_CHARS);
        }
        boolean updated = submissionService.updateSubmissionJudgeStatusBySnowflake(
                judgeInfo.getSnowflakeId(),
                result.getStatus(),
                result.getRunTime(),
                result.getMemory(),
                storedError,
                storedPass,
                storedTest
        );
        if (!updated) {
            logger.warn("评测结果写入失败，提交记录可能已被删除或状态已变化（如被重新保存）: snowflakeId={}",
                    judgeInfo.getSnowflakeId());
        }
        // 先推送最终结果，再做比赛统计/标签/一血后处理，降低用户感知延迟。
        sendUpdate(judgeInfo, result.getStatus(), result.getRunTime(), result.getMemory(), storedError, storedPass, storedTest,
                pushCaseInput, pushCaseExpected, pushActualOutput);
        // 后处理（比赛统计/标签/一血）失败绝不能覆盖已经得出的评测结果；
        // 比赛榜单/统计均从 submission 表派生，后处理失败不影响名次。
        try {
            if (oiSettlement) {
                submissionService.processOiSubmission(judgeInfo, result.getStatus());
            } else {
                submissionService.processSubmission(judgeInfo, result.getStatus());
            }
        } catch (Exception e) {
            logger.error("评测后处理失败（不影响评测结果）: snowflakeId={}", judgeInfo.getSnowflakeId(), e);
        }
        logger.info("评测完成: snowflakeId={}", judgeInfo.getSnowflakeId());
    }

    private void markJudgeError(JudgeInfo judgeInfo) {
        if (judgeInfo.getSnowflakeId() == null) {
            return;
        }
        try {
            boolean updated = submissionService.markJudgeErrorIfPending(
                    judgeInfo.getSnowflakeId(), JUDGE_ERROR_DESCRIPTION);
            if (updated) {
                sendUpdate(judgeInfo, "判题错误", null, null, null, null, null);
            } else {
                logger.info("提交已有最终结果，跳过判题错误推送: snowflakeId={}", judgeInfo.getSnowflakeId());
            }
        } catch (DataAccessException e) {
            logger.error("标记判题错误遇到数据库异常，交由重试/死信处理: snowflakeId={}",
                    judgeInfo.getSnowflakeId(), e);
            throw e;
        } catch (Exception e) {
            logger.error("标记判题错误失败: snowflakeId={}", judgeInfo.getSnowflakeId(), e);
        }
    }

    private void sendUpdate(JudgeInfo judgeInfo, String status, Long time, Long memory, String errorInfo, Integer passCount, Integer testCount) {
        sendUpdate(judgeInfo, status, time, memory, errorInfo, passCount, testCount, null, null, null);
    }

    private void sendUpdate(JudgeInfo judgeInfo, String status, Long time, Long memory, String errorInfo,
                            Integer passCount, Integer testCount,
                            String caseInput, String caseExpected, String actualOutput) {
        try {
            Map<String, Object> data = new HashMap<>();
            data.put("snowflakeId", String.valueOf(judgeInfo.getSnowflakeId())); // Ensure it's a string for JS
            data.put("status", status);
            data.put("description", JudgeStatusDescriber.describe(status, "submit"));
            data.put("time", time);
            data.put("memory", memory);
            data.put("errorInfo", errorInfo);
            data.put("passCount", passCount);
            data.put("testCount", testCount);
            // 仅在非比赛 + 非 AC 时由调用方填入；为空则不下发，避免泄露给比赛页面
            if (caseInput != null) data.put("caseInput", caseInput);
            if (caseExpected != null) data.put("caseExpected", caseExpected);
            if (actualOutput != null) data.put("actualOutput", actualOutput);

            String json = objectMapper.writeValueAsString(data);
            judgeWebSocketHandler.sendMessageToUser(judgeInfo.getUserId(), json);
        } catch (Exception e) {
            logger.error("Failed to send WebSocket update", e);
        }
    }

    private static String truncate(String text, int max) {
        if (text == null) return null;
        if (text.length() <= max) return text;
        return text.substring(0, max) + "\n...(已截断)";
    }
}
