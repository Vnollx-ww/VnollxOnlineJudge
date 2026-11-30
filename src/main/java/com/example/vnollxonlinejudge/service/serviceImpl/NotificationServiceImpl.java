package com.example.vnollxonlinejudge.service.serviceImpl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.NotificationMapper;
import com.example.vnollxonlinejudge.model.entity.User;
import com.example.vnollxonlinejudge.model.vo.notification.NotificationVo;
import com.example.vnollxonlinejudge.model.entity.Notification;
import com.example.vnollxonlinejudge.service.*;
import com.example.vnollxonlinejudge.websocket.NotificationWebSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification> implements NotificationService {
    private final UserService userService;
    private final NotificationWebSocketHandler notificationWebSocketHandler;
    
    @Autowired
    public NotificationServiceImpl(UserService userService, NotificationWebSocketHandler notificationWebSocketHandler) {
        this.userService = userService;
        this.notificationWebSocketHandler = notificationWebSocketHandler;
    }

    @Override
    @Transactional
    public List<NotificationVo> sendNotification(Notification notification, Long userId) {
        if (!userId.equals(0L)) {
            List<Notification> notificationList = userService.getUserIdList(userId).stream()
                    .map(id -> Notification.builder()
                            .title(notification.getTitle())
                            .description(notification.getDescription())
                            .createTime(notification.getCreateTime())
                            .userId((long) id)
                            .isRead(false)
                            .build())
                    .collect(Collectors.toList());
            this.saveBatch(notificationList);
            for (Notification n : notificationList) {
                notificationWebSocketHandler.sendNotificationToUser(n.getUserId(), new NotificationVo(n));
            }
            return notificationList.stream()
                    .map(NotificationVo::new)
                    .collect(Collectors.toList());
        } else {
            if (notification.getIsRead() == null) {
                notification.setIsRead(false);
            }
            this.save(notification);
            notificationWebSocketHandler.sendNotificationToUser(notification.getUserId(), new NotificationVo(notification));
            return List.of(new NotificationVo(notification));
        }
    }

    @Override
    @Transactional
    public List<NotificationVo> sendTargetedNotification(Notification notification, Long senderUserId, List<Long> targetUserIds) {
        List<Long> recipientIds;
        if (targetUserIds == null || targetUserIds.isEmpty()) {
            recipientIds = userService.getUserIdList(senderUserId).stream()
                    .map(id -> (long) (int) id)
                    .collect(Collectors.toList());
        } else {
            recipientIds = targetUserIds;
        }

        List<Notification> notificationList = recipientIds.stream()
                .map(id -> Notification.builder()
                        .title(notification.getTitle())
                        .description(notification.getDescription())
                        .createTime(notification.getCreateTime())
                        .userId(id)
                        .isRead(false)
                        .build())
                .collect(Collectors.toList());
        this.saveBatch(notificationList);
        for (Notification n : notificationList) {
            notificationWebSocketHandler.sendNotificationToUser(n.getUserId(), new NotificationVo(n));
        }
        return notificationList.stream()
                .map(NotificationVo::new)
                .collect(Collectors.toList());
    }

    @Override
    public NotificationVo updateNotification(Long id, String title, String description) {
        Notification notification = this.getById(id);
        if (notification == null) {
            throw new BusinessException("通知不存在或已被删除");
        }
        notification.setTitle(title);
        notification.setDescription(description);
        this.updateById(notification);
        return new NotificationVo(notification);
    }


    @Override
    public void deleteNotification(Long id, Long userId) {
        QueryWrapper<Notification> wrapper = new QueryWrapper<>();
        wrapper.eq("id", id).eq("user_id", userId);
        if (this.count(wrapper) == 0) {
            throw new BusinessException("通知不存在或已被删除");
        }
        this.baseMapper.delete(wrapper);
    }

    @Override
    public List<NotificationVo> getNotificationList(Long userId,int pageNum, int pageSize, String keyword, String status) {
        Page<Notification> page = new Page<>(pageNum, pageSize);
        QueryWrapper<Notification>wrapper=new QueryWrapper<>();
        wrapper.eq("user_id", userId);
        if (StringUtils.isNotBlank(keyword)){
            wrapper.like("title",keyword);
        }
        if (StringUtils.isNotBlank(status)){
            if (status.equals("false")){
                wrapper.eq("is_read",false);
            } else if (status.equals("true")){
                wrapper.eq("is_read",true);
            }
        }
        wrapper.orderByDesc("create_time");
        Page<Notification> result = this.page(page,wrapper);
        return result.getRecords().stream()
                .map(NotificationVo::new)
                .collect(Collectors.toList());
    }

    @Override
    public Long getNotificationCount(Long userId,String status,String keyword) {
        QueryWrapper<Notification>wrapper=new QueryWrapper<>();
        wrapper.eq("user_id",userId);
        if (StringUtils.isNotBlank(keyword)){
            wrapper.like("title",keyword);
        }
        if (StringUtils.isNotBlank(status)){
            if (status.equals("false")){
                wrapper.eq("is_read",false);
            } else if (status.equals("true")) {
                wrapper.eq("is_read", true);
            }
        }
        return this.count(wrapper);
    }

    @Override
    public NotificationVo getNotificationInfo(Long nid, Long userId) {
        Notification notification = getOwnedNotification(nid, userId);
        if (!Boolean.TRUE.equals(notification.getIsRead())) {
            UpdateWrapper<Notification> updateWrapper = new UpdateWrapper<>();
            updateWrapper.eq("id", nid).eq("user_id", userId).set("is_read", true);
            this.update(updateWrapper);
            notification.setIsRead(true);
        }
        return new NotificationVo(notification);
    }

    @Override
    public NotificationVo markAsRead(Long id, Long userId) {
        Notification notification = getOwnedNotification(id, userId);
        if (!Boolean.TRUE.equals(notification.getIsRead())) {
            UpdateWrapper<Notification> updateWrapper = new UpdateWrapper<>();
            updateWrapper.eq("id", id).eq("user_id", userId).set("is_read", true);
            this.update(updateWrapper);
            notification.setIsRead(true);
        }
        return new NotificationVo(notification);
    }

    private Notification getOwnedNotification(Long id, Long userId) {
        QueryWrapper<Notification> wrapper = new QueryWrapper<>();
        wrapper.eq("id", id).eq("user_id", userId);
        Notification notification = this.getOne(wrapper);
        if (notification == null) {
            throw new BusinessException("通知不存在或已被删除");
        }
        return notification;
    }
}
