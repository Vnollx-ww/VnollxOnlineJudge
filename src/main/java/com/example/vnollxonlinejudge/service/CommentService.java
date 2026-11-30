package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.model.dto.comment.PublishCommentDTO;
import com.example.vnollxonlinejudge.model.vo.comment.CommentInfoVO;

import java.util.List;


public interface CommentService {
    CommentInfoVO publishComment(PublishCommentDTO dto,Long userId);
    void deleteComment(Long id, Long userId);
    List<CommentInfoVO> getCommentList(Long problemId);
}
