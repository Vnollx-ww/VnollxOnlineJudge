package com.example.vnollxonlinejudge.service;
import com.example.vnollxonlinejudge.model.dto.admin.AdminSaveProblemDTO;
import com.example.vnollxonlinejudge.model.entity.Problem;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemVo;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemBasicVo;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ProblemService {
    Problem getById(Long id);

    /** 仅查询 id、title，避免加载题面与样例 */
    Problem getProblemTitleRow(Long problemId);

    /** 仅查询 id、time_limit、memory_limit，供提交时取评测限制 */
    Problem getProblemLimits(Long problemId);

    /** 批量查询题目评测限制（id/time_limit/memory_limit），供 OI 赛后结算避免逐题查询。 */
    Map<Long, Problem> getProblemLimitMap(Collection<Long> ids);

    /** 批量查询题目基础信息（id/title/difficulty），避免逐题查询。 */
    Map<Long, ProblemBasicVo> getProblemBasicMap(Collection<Long> ids);

    ProblemVo createProblem(AdminSaveProblemDTO dto);

    void deleteProblemByAdmin(Long id);
    ProblemVo updateProblem(AdminSaveProblemDTO dto);

    ProblemVo getProblemInfo(Long problemId, Long competitionId,String name);

    List<String> getTagNames(Long problemId);
    List<ProblemVo> getProblemList(String name, Long problemId, int offset, int size, boolean ok);

    List<ProblemVo> getProblemList(String name, Long problemId, int offset, int size, boolean ok, String tag);

    List<ProblemVo> getProblemList(String name, Long problemId, int offset, int size, boolean ok, List<String> tags);

    Long getCount(String keyword, Long problemId,boolean ok);

    Long getCount(String keyword, Long problemId, boolean ok, String tag);

    Long getCount(String keyword, Long problemId, boolean ok, List<String> tags);
    boolean isSolved(Long problemId,Long userId,Long competitionId);
    void updatePassCount(Long problemId, int ok);
    void addUserSolveRecord(Long problemId,Long userId,Long competitionId,String problemName);

    List<Long> getAllProblemId();
    
    List<ProblemBasicVo> getAllProblemBasicInfo();
}
