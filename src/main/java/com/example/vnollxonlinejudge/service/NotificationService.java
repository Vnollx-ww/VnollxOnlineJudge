package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.model.entity.Notification;
import com.example.vnollxonlinejudge.model.vo.notification.NotificationVo;

import java.util.List;

public interface NotificationService {
    List<NotificationVo> sendNotification(Notification notification,Long userId);
    List<NotificationVo> sendTargetedNotification(Notification notification, Long senderUserId, List<Long> targetUserIds);
    NotificationVo updateNotification(Long id,String title,String description);
    void deleteNotification(Long id, Long userId);
    List<NotificationVo> getNotificationList(Long userId,int pageNum, int pageSize, String keyword, String status);
    Long getNotificationCount(Long userId,String status,String keyword);
    NotificationVo getNotificationInfo(Long nid, Long userId);
    NotificationVo markAsRead(Long id, Long userId);
}
