package com.example.vnollxonlinejudge.websocket;

import com.example.vnollxonlinejudge.service.serviceImpl.JudgeServiceImpl;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
public class JudgeWebSocketHandler extends TextWebSocketHandler {
    private static final Logger logger = LoggerFactory.getLogger(JudgeWebSocketHandler.class);
    // 线程安全的用户会话映射: userId -> 会话列表（支持多标签页）
    private static final Map<Long, List<WebSocketSession>> userSessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(@NotNull WebSocketSession session) throws Exception {
        Long userId = sessionUserId(session);
        if (userId != null) {
            userSessions.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>()).add(session);
            //logger.info("WebSocket 连接建立: userId={}, 当前连接数={}", userId, userSessions.get(userId).size());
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
                //logger.info("WebSocket 连接关闭: userId={}, 剩余连接数={}, 关闭原因={}", userId, remaining, status);
            }
        }
    }

    public void sendMessageToUser(Long userId, String message) {
        List<WebSocketSession> sessions = userSessions.get(userId);
        if (sessions != null && !sessions.isEmpty()) {
            int sentCount = 0;
            for (WebSocketSession session : sessions) {
                if (session.isOpen()) {
                    try {
                        session.sendMessage(new TextMessage(message));
                        sentCount++;
                    } catch (IOException e) {
                        logger.error("发送消息失败: {}", e.getMessage());
                    }
                }
            }
            logger.info("WebSocket 消息已发送: userId={}, 发送到 {} 个连接", userId, sentCount);
        } else {
            logger.warn("WebSocket 发送失败: userId={} 无活跃连接", userId);
        }
    }

    private Long sessionUserId(WebSocketSession session) {
        Object userId = session.getAttributes().get("userId");
        return userId instanceof Long ? (Long) userId : null;
    }
}
