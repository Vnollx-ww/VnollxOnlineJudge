package com.example.vnollxonlinejudge.websocket;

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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class CompetitionFirstBloodWebSocketHandler extends TextWebSocketHandler {
    private static final Logger logger = LoggerFactory.getLogger(CompetitionFirstBloodWebSocketHandler.class);
    private static final Map<Long, List<WebSocketSession>> competitionSessions = new ConcurrentHashMap<>();

    private final ObjectMapper objectMapper;

    @Autowired
    public CompetitionFirstBloodWebSocketHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(@NotNull WebSocketSession session) throws Exception {
        Long competitionId = sessionCompetitionId(session);
        if (competitionId != null) {
            competitionSessions.computeIfAbsent(competitionId, k -> new CopyOnWriteArrayList<>()).add(session);
            logger.info("[CompetitionFirstBloodWS] 连接建立: competitionId={}, 当前连接数={}", competitionId, competitionSessions.get(competitionId).size());
        } else {
            session.close(CloseStatus.BAD_DATA);
        }
    }

    @Override
    public void afterConnectionClosed(@NotNull WebSocketSession session, @NotNull CloseStatus status) throws Exception {
        Long competitionId = sessionCompetitionId(session);
        if (competitionId != null) {
            List<WebSocketSession> sessions = competitionSessions.get(competitionId);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    competitionSessions.remove(competitionId);
                }
                logger.info("[CompetitionFirstBloodWS] 连接关闭: competitionId={}, 剩余连接数={}", competitionId, sessions.size());
            }
        }
    }

    @Override
    protected void handleTextMessage(@NotNull WebSocketSession session, @NotNull TextMessage message) throws Exception {
        if (message.getPayload().contains("\"type\":\"ping\"")) {
            session.sendMessage(new TextMessage("{\"type\":\"pong\"}"));
        }
    }

    public void sendFirstBlood(Long competitionId, Long problemId, String problemLabel, String problemTitle, String participantName) {
        List<WebSocketSession> sessions = competitionSessions.get(competitionId);
        if (sessions == null || sessions.isEmpty()) {
            logger.debug("[CompetitionFirstBloodWS] 比赛无活跃连接: competitionId={}", competitionId);
            return;
        }
        try {
            Map<String, Object> data = new HashMap<>();
            data.put("type", "first_blood");
            data.put("competitionId", competitionId);
            data.put("problemId", problemId);
            data.put("problemLabel", problemLabel);
            data.put("problemTitle", problemTitle);
            data.put("participantName", participantName);
            data.put("message", participantName + " 拿下《" + problemLabel + ". " + problemTitle + "》一血！");
            String json = objectMapper.writeValueAsString(data);
            int sentCount = 0;
            for (WebSocketSession session : sessions) {
                if (session.isOpen()) {
                    try {
                        session.sendMessage(new TextMessage(json));
                        sentCount++;
                    } catch (IOException e) {
                        logger.error("[CompetitionFirstBloodWS] 发送一血消息失败: {}", e.getMessage());
                    }
                }
            }
            logger.info("[CompetitionFirstBloodWS] 一血已推送: competitionId={}, problemId={}, 发送到 {} 个连接", competitionId, problemId, sentCount);
        } catch (Exception e) {
            logger.error("[CompetitionFirstBloodWS] 序列化一血消息失败: {}", e.getMessage());
        }
    }

    private Long sessionCompetitionId(WebSocketSession session) {
        Object competitionId = session.getAttributes().get("competitionId");
        return competitionId instanceof Long ? (Long) competitionId : null;
    }
}
