package com.example.vnollxonlinejudge.websocket;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.service.CompetitionAccessService;
import com.example.vnollxonlinejudge.service.WsTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WsTicketHandshakeInterceptorTest {

    @Mock
    private WsTicketService wsTicketService;

    @Mock
    private CompetitionAccessService competitionAccessService;

    @Mock
    private ServerHttpRequest request;

    @Mock
    private ServerHttpResponse response;

    private WsTicketHandshakeInterceptor interceptor;
    private WebSocketHandler handler;

    @BeforeEach
    void setUp() {
        interceptor = new WsTicketHandshakeInterceptor(wsTicketService, competitionAccessService);
        handler = mock(WebSocketHandler.class);
    }

    @Test
    void rejectsMissingOrInvalidTicket() {
        when(request.getURI()).thenReturn(URI.create("ws://localhost/ws/judge"));
        when(wsTicketService.consume(null)).thenReturn(null);

        Map<String, Object> attributes = new HashMap<>();
        assertThat(interceptor.beforeHandshake(request, response, handler, attributes)).isFalse();
        verify(response).setStatusCode(HttpStatus.UNAUTHORIZED);
        assertThat(attributes).isEmpty();
    }

    @Test
    void acceptsValidTicketAndStoresUserId() {
        when(request.getURI()).thenReturn(URI.create("ws://localhost/ws/judge?ticket=abc"));
        when(wsTicketService.consume("abc")).thenReturn(7L);

        Map<String, Object> attributes = new HashMap<>();
        assertThat(interceptor.beforeHandshake(request, response, handler, attributes)).isTrue();
        assertThat(attributes).containsEntry("userId", 7L);
        verify(competitionAccessService, never()).requireAccess(org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void rejectsCompetitionWhenAccessDenied() {
        when(request.getURI()).thenReturn(URI.create("ws://localhost/ws/competition/first-blood?ticket=abc&competitionId=3"));
        when(wsTicketService.consume("abc")).thenReturn(7L);
        when(competitionAccessService.requireAccess(3L, 7L))
                .thenThrow(new BusinessException("请输入比赛密码后访问"));

        Map<String, Object> attributes = new HashMap<>();
        assertThat(interceptor.beforeHandshake(request, response, handler, attributes)).isFalse();
        verify(response).setStatusCode(HttpStatus.FORBIDDEN);
        assertThat(attributes).isEmpty();
    }

    @Test
    void acceptsFirstBloodOnlyWithCompetitionIdAndAccess() {
        when(request.getURI()).thenReturn(URI.create("ws://localhost/ws/competition/first-blood?ticket=abc&competitionId=3"));
        when(wsTicketService.consume("abc")).thenReturn(7L);
        when(competitionAccessService.requireAccess(3L, 7L)).thenReturn(null);

        Map<String, Object> attributes = new HashMap<>();
        assertThat(interceptor.beforeHandshake(request, response, handler, attributes)).isTrue();
        assertThat(attributes).containsEntry("userId", 7L).containsEntry("competitionId", 3L);
    }

    @Test
    void rejectsFirstBloodWithoutCompetitionId() {
        when(request.getURI()).thenReturn(URI.create("ws://localhost/ws/competition/first-blood?ticket=abc"));
        when(wsTicketService.consume("abc")).thenReturn(7L);

        Map<String, Object> attributes = new HashMap<>();
        assertThat(interceptor.beforeHandshake(request, response, handler, attributes)).isFalse();
        verify(response).setStatusCode(HttpStatus.BAD_REQUEST);
    }
}
