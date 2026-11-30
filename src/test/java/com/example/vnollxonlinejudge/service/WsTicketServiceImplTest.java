package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.service.serviceImpl.WsTicketServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WsTicketServiceImplTest {

    @Mock
    private RedisService redisService;

    @Mock
    private CompetitionAccessService competitionAccessService;

    private WsTicketServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new WsTicketServiceImpl(redisService, competitionAccessService);
    }

    @Test
    void issueRequiresUserId() {
        assertThatThrownBy(() -> service.issue(null, null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void issueChecksCompetitionAccessWhenCompetitionProvided() {
        when(competitionAccessService.requireAccess(3L, 7L)).thenReturn(null);
        when(redisService.setIfAbsent(anyString(), eq("7"), eq(60L))).thenReturn(true);

        String ticket = service.issue(7L, 3L);

        assertThat(ticket).hasSize(32);
        verify(competitionAccessService).requireAccess(3L, 7L);
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(redisService).setIfAbsent(key.capture(), eq("7"), eq(60L));
        assertThat(key.getValue()).isEqualTo("ws:ticket:" + ticket);
    }

    @Test
    void issueRetriesOnCollision() {
        when(redisService.setIfAbsent(anyString(), eq("7"), anyLong())).thenReturn(false, true);

        String ticket = service.issue(7L, null);

        assertThat(ticket).hasSize(32);
        verify(redisService, org.mockito.Mockito.times(2)).setIfAbsent(anyString(), eq("7"), eq(60L));
    }

    @Test
    void issueFailsAfterRepeatedCollisions() {
        when(redisService.setIfAbsent(anyString(), eq("7"), anyLong())).thenReturn(false);

        assertThatThrownBy(() -> service.issue(7L, null)).isInstanceOf(BusinessException.class);
        verify(redisService, org.mockito.Mockito.times(3)).setIfAbsent(anyString(), eq("7"), eq(60L));
    }

    @Test
    void consumeReturnsNullForBlankOrMissingTicket() {
        assertThat(service.consume(null)).isNull();
        assertThat(service.consume(" ")).isNull();
        when(redisService.getAndDelete("ws:ticket:abc")).thenReturn(null);
        assertThat(service.consume("abc")).isNull();
    }

    @Test
    void consumeReturnsUserIdAndIsOneTime() {
        when(redisService.getAndDelete("ws:ticket:abc")).thenReturn("7");

        assertThat(service.consume("abc")).isEqualTo(7L);
        verify(redisService).getAndDelete("ws:ticket:abc");
        verify(redisService, never()).getValueByKey(anyString());
    }

    @Test
    void consumeReturnsNullForMalformedValue() {
        when(redisService.getAndDelete("ws:ticket:abc")).thenReturn("not-a-number");
        assertThat(service.consume("abc")).isNull();
    }
}
