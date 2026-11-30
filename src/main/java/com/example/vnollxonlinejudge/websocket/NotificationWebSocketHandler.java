package com.example.vnollxonlinejudge.websocket;

import com.example.vnollxonlinejudge.model.vo.notification.NotificationVo;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class NotificationWebSocketHandler extends TextWebSocketHandler {
    private static final Logger logger = LoggerFactory.getLogger(NotificationWebSocketHandler.class);
    
    // 线程安全的用户会话映射: userId -> 会话列表（支持多标签页）
    private static final Map<Long, List<WebSocketSession>> userSessions = new ConcurrentHashMap<>();
    
    private final ObjectMapper objectMapper;
    
    @Autowired
    public NotificationWebSocketHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(@NotNull WebSocketSession session) throws Exception {
        Long userId = sessionUserId(session);
        if (userId != null) {
            userSessions.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>()).add(session);
            logger.info("[NotificationWS] 连接建立: userId={}, 当前连接数={}", userId, userSessions.get(userId).size());
        } else {
            session.close(CloseStatus.BAD_DATA);
        }
    }

    @Override
    public void afterConnectionClosed(@NotNull WebSocketSession session, @NotNull CloseStatus status) throws Exception {
        Long userId = sessionUserId(session);
        if (userId != null) {
            List<WebSocketSession> sessions = userSessions.get(userId);
            if (sessions != null) {
                sessions.remove(session);
                int remaining = sessions.size();
                if (sessions.isEmpty()) {
                    userSessions.remove(userId);
                }
                logger.info("[NotificationWS] 连接关闭: userId={}, 剩余连接数={}", userId, remaining);
            }
        }
    }

    @Override
    protected void handleTextMessage(@NotNull WebSocketSession session, @NotNull TextMessage message) throws Exception {
        // 处理心跳消息
        String payload = message.getPayload();
        if (payload.contains("\"type\":\"ping\"")) {
            session.sendMessage(new TextMessage("{\"type\":\"pong\"}"));
        }
    }

    /**
     * 向指定用户推送通知
     */
    public void sendNotificationToUser(Long userId, NotificationVo notification) {
        List<WebSocketSession> sessions = userSessions.get(userId);
        if (sessions != null && !sessions.isEmpty()) {
            try {
                String message = objectMapper.writeValueAsString(notification);
                int sentCount = 0;
                for (WebSocketSession session : sessions) {
                    if (session.isOpen()) {
                        try {
                            session.sendMessage(new TextMessage(message));
                            sentCount++;
                        } catch (IOException e) {
                            logger.error("[NotificationWS] 发送消息失败: {}", e.getMessage());
                        }
                    }
                }
                logger.info("[NotificationWS] 通知已推送: userId={}, 发送到 {} 个连接, 标题={}", userId, sentCount, notification.getTitle());
            } catch (Exception e) {
                logger.error("[NotificationWS] 序列化通知失败: {}", e.getMessage());
            }
        } else {
            logger.debug("[NotificationWS] 用户无活跃连接: userId={}", userId);
        }
    }

    private Long sessionUserId(WebSocketSession session) {
        Object userId = session.getAttributes().get("userId");
        return userId instanceof Long ? (Long) userId : null;
    }
}
