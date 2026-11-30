package com.example.vnollxonlinejudge.websocket;

import com.example.vnollxonlinejudge.service.CompetitionAccessService;
import com.example.vnollxonlinejudge.service.WsTicketService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Map;

/**
 * 校验 WebSocket 一次性 ticket，并把服务端确认的 userId/competitionId 写入会话属性。
 * 绝不再信任 URL 中直接传入的 userId。
 */
@Component
public class WsTicketHandshakeInterceptor implements HandshakeInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(WsTicketHandshakeInterceptor.class);
    private static final String FIRST_BLOOD_PATH = "/ws/competition/first-blood";

    private final WsTicketService wsTicketService;
    private final CompetitionAccessService competitionAccessService;

    public WsTicketHandshakeInterceptor(WsTicketService wsTicketService,
                                        CompetitionAccessService competitionAccessService) {
        this.wsTicketService = wsTicketService;
        this.competitionAccessService = competitionAccessService;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        URI uri = request.getURI();
        MultiValueMap<String, String> params = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
        Long userId = wsTicketService.consume(params.getFirst("ticket"));
        if (userId == null) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        Long competitionId = parseCompetitionId(params.getFirst("competitionId"));
        if (competitionId != null) {
            try {
                competitionAccessService.requireAccess(competitionId, userId);
            } catch (Exception e) {
                logger.debug("WebSocket 比赛访问校验失败: userId={}, competitionId={}, error={}", userId, competitionId, e.getMessage());
                response.setStatusCode(HttpStatus.FORBIDDEN);
                return false;
            }
        } else if (uri.getPath() != null && uri.getPath().endsWith(FIRST_BLOOD_PATH)) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        attributes.put("userId", userId);
        if (competitionId != null) {
            attributes.put("competitionId", competitionId);
        }
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // no-op
    }

    private Long parseCompetitionId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            long competitionId = Long.parseLong(value);
            return competitionId > 0 ? competitionId : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
