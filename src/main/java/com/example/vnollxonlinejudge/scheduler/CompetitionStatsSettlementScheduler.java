package com.example.vnollxonlinejudge.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.vnollxonlinejudge.mapper.CompetitionMapper;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.service.CompetitionService;
import com.example.vnollxonlinejudge.utils.DateTimeUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 比赛统计结算任务：把 submission 表的最终结果结算到 competition_problem / competition_user。
 *
 * <p>覆盖进行中的比赛以及结束后 24 小时内的比赛，因此应用短暂重启或评测积压后仍能在窗口内补结算。
 * 结算完全从 submission 表重算，不依赖 Redis，Redis 丢失不会再造成数据归零。</p>
 */
@Component
public class CompetitionStatsSettlementScheduler {
    private static final Logger logger = LoggerFactory.getLogger(CompetitionStatsSettlementScheduler.class);
    /** 结算回看窗口：覆盖评测积压导致的延迟结算，幂等重算。 */
    private static final long LOOKBACK_SECONDS = 24 * 60 * 60L;

    private final CompetitionMapper competitionMapper;
    private final CompetitionService competitionService;

    public CompetitionStatsSettlementScheduler(CompetitionMapper competitionMapper,
                                               CompetitionService competitionService) {
        this.competitionMapper = competitionMapper;
        this.competitionService = competitionService;
    }

    /**
     * 每 5 分钟执行一次。比赛时间以北京墙钟字符串存储，这里显式使用 Asia/Shanghai，
     * 避免 UTC 服务器上窗口偏移 8 小时。
     */
    @Scheduled(fixedDelay = 5 * 60 * 1000, initialDelay = 60 * 1000)
    public void settleCompetitionStats() {
        LocalDateTime now = LocalDateTime.now(DateTimeUtils.BEIJING_ZONE);
        String nowStr = DateTimeUtils.format(now);
        String cutoff = DateTimeUtils.format(now.minusSeconds(LOOKBACK_SECONDS));

        QueryWrapper<Competition> wrapper = new QueryWrapper<>();
        wrapper.select("id")
                .le("begin_time", nowStr)
                .ge("end_time", cutoff);
        List<Competition> competitions = competitionMapper.selectList(wrapper);
        if (competitions.isEmpty()) {
            return;
        }

        int settled = 0;
        for (Competition competition : competitions) {
            try {
                competitionService.settleStats(competition.getId());
                settled++;
            } catch (Exception e) {
                logger.error("结算比赛统计失败: competitionId={}", competition.getId(), e);
            }
        }
        logger.info("比赛统计结算完成: {}/{} 场", settled, competitions.size());
    }
}
