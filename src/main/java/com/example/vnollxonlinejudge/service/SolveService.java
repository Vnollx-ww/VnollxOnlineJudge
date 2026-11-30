package com.example.vnollxonlinejudge.service;
import com.example.vnollxonlinejudge.model.vo.solve.SolveVo;

import java.util.List;

public interface SolveService {
    void createSolve(String content, Long problemId, Long userId, String title);
    SolveVo getSolve(Long id);
    List<SolveVo> getAllSolves(Long problemId);
    
    // 管理员功能
    List<SolveVo> getAllSolvesForAdmin(int page, int size, String keyword, Integer status);
    SolveVo createSolveForAdmin(String content, String name, Long problemId, String title, String problemName);
    SolveVo updateSolve(Long id, String content, String name, Long problemId, String title, String problemName);
    SolveVo updateSolveStatus(Long id, Integer status);
    void deleteSolve(Long id);
    Long getSolveCount(String keyword, Integer status);
}
