package com.example.vnollxonlinejudge.service.serviceImpl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vnollxonlinejudge.convert.CommentConvert;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.CommentMapper;
import com.example.vnollxonlinejudge.mapper.UserMapper;
import com.example.vnollxonlinejudge.model.dto.comment.PublishCommentDTO;
import com.example.vnollxonlinejudge.model.entity.Comment;
import com.example.vnollxonlinejudge.model.entity.Notification;
import com.example.vnollxonlinejudge.model.entity.User;
import com.example.vnollxonlinejudge.model.vo.comment.CommentInfoVO;
import com.example.vnollxonlinejudge.producer.NotificationProducer;
import com.example.vnollxonlinejudge.service.CommentService;
import com.example.vnollxonlinejudge.utils.DateTimeUtils;
import com.example.vnollxonlinejudge.utils.UserContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class CommentServiceImpl extends ServiceImpl<CommentMapper, Comment> implements CommentService {
    private final NotificationProducer notificationProducer;
    private final CommentConvert commentConvert;
    private final UserMapper userMapper;
    @Autowired
    public CommentServiceImpl(
            NotificationProducer notificationProducer,
            CommentConvert commentConvert,
            UserMapper userMapper
    ) {
        this.notificationProducer=notificationProducer;
        this.commentConvert=commentConvert;
        this.userMapper=userMapper;
    }

    @Override
    @Transactional
    public CommentInfoVO publishComment(PublishCommentDTO dto,Long userId) {
        if (dto.getProblemId() == null || dto.getContent() == null || dto.getContent().isBlank()) {
            throw new BusinessException("评论内容不能为空");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        Comment parent = null;
        if (dto.getParentId() != null && dto.getParentId() != 0) {
            parent = this.getById(dto.getParentId());
            if (parent == null || !Objects.equals(parent.getProblemId(), dto.getProblemId())) {
                throw new BusinessException("回复的评论不存在");
            }
        }

        Comment comment = Comment.builder()
                .problemId(dto.getProblemId())
                .parentId(dto.getParentId())
                .content(dto.getContent())
                .userId(userId)
                .username(user.getName())
                .createTime(DateTimeUtils.nowString())
                .build();
        this.save(comment);

        CommentInfoVO commentInfoVO = new CommentInfoVO(comment);
        commentInfoVO.setUserAvatar(user.getAvatar());
        if (parent != null) {
            commentInfoVO.setParentUsername(parent.getUsername());
        }

        Long receiveUserId = parent == null ? null : parent.getUserId();
        if (receiveUserId == null || receiveUserId == 0 || Objects.equals(userId, receiveUserId)) {
            return commentInfoVO;
        }

        Notification notification = Notification.builder()
                .title("回复通知")
                .description(String.format("%s 在问题 #%s 中回复了你：%s",
                        user.getName(), dto.getProblemId(), dto.getContent()))
                .createTime(DateTimeUtils.nowString())
                .userId(receiveUserId)
                .commentId(comment.getId())
                .build();
        notificationProducer.sendNotification(notification);
        return commentInfoVO;
    }

    @Override
    public void deleteComment(Long id, Long userId) {
        Comment comment = this.getById(id);
        if (comment == null) {
            throw new BusinessException("评论不存在或已被删除");
        }
        if (!Objects.equals(comment.getUserId(), userId) && !UserContextHolder.isAdmin()) {
            throw new BusinessException("无权删除该评论");
        }
        this.baseMapper.deleteById(id);
    }

    @Override
    public List<CommentInfoVO> getCommentList(Long problemId) {
        // 查询该问题下的所有评论
        QueryWrapper<Comment> wrapper = new QueryWrapper<>();
        wrapper.eq("problem_id", problemId);
        wrapper.orderByDesc("create_time");

        List<Comment> allComments = this.list(wrapper);

        if (CollectionUtils.isEmpty(allComments)) {
            return new ArrayList<>();
        }

        // 创建所有VO对象并建立映射关系
        Map<Long, CommentInfoVO> voMap = new HashMap<>();
        List<CommentInfoVO> result = new ArrayList<>();

        // 收集所有用户ID，批量查询用户头像
        Set<Long> userIds = new HashSet<>();
        for (Comment comment : allComments) {
            userIds.add(comment.getUserId());
        }
        
        // 批量查询用户头像
        Map<Long, String> userAvatarMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<User> users = userMapper.selectBatchIds(userIds);
            for (User user : users) {
                userAvatarMap.put(user.getId(), user.getAvatar());
            }
        }
        
        // 第一遍：创建所有VO对象
        for (Comment comment : allComments) {
            CommentInfoVO vo = new CommentInfoVO(comment);
            vo.setUserAvatar(userAvatarMap.get(comment.getUserId()));
            voMap.put(comment.getId(), vo);
        }

        // 第二遍：设置父评论用户名并构建分组结构
        for (Comment comment : allComments) {
            CommentInfoVO currentVO = voMap.get(comment.getId());
            
            // 如果有父评论，设置父评论用户名
            if (comment.getParentId() != null && comment.getParentId() != 0) {
                CommentInfoVO parentVO = voMap.get(comment.getParentId());
                if (parentVO != null) {
                    currentVO.setParentUsername(parentVO.getUsername());
                }
            }
            
            // 如果是顶级评论（没有父评论），直接添加到结果列表
            if (comment.getParentId() == null || comment.getParentId() == 0) {
                result.add(currentVO);
            } else {
                // 如果是子评论，找到对应的顶级评论，添加到其子评论列表中
                CommentInfoVO topLevelComment = findTopLevelComment(comment, voMap);
                if (topLevelComment != null) {
                    if (topLevelComment.getSubcommentList() == null) {
                        topLevelComment.setSubcommentList(new ArrayList<>());
                    }
                    topLevelComment.getSubcommentList().add(currentVO);
                }
            }
        }

        return result;
    }

    // 递归查找顶级评论
    private CommentInfoVO findTopLevelComment(Comment comment, Map<Long, CommentInfoVO> voMap) {
        if (comment.getParentId() == null || comment.getParentId() == 0) {
            return voMap.get(comment.getId());
        }
        
        // 递归查找顶级评论
        CommentInfoVO parentVO = voMap.get(comment.getParentId());
        if (parentVO != null) {
            // 如果父评论是顶级评论，直接返回
            if (parentVO.getParentId() == null || parentVO.getParentId() == 0) {
                return parentVO;
            } else {
                // 如果父评论也是子评论，继续向上查找
                return findTopLevelCommentById(comment.getParentId(), voMap);
            }
        }
        
        return null;
    }

    // 通过ID递归查找顶级评论
    private CommentInfoVO findTopLevelCommentById(Long commentId, Map<Long, CommentInfoVO> voMap) {
        CommentInfoVO commentVO = voMap.get(commentId);
        if (commentVO == null) {
            return null;
        }
        
        if (commentVO.getParentId() == null || commentVO.getParentId() == 0) {
            return commentVO;
        } else {
            return findTopLevelCommentById(commentVO.getParentId(), voMap);
        }
    }

}

