package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.CompetitionMapper;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.service.serviceImpl.CompetitionAccessServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;

import static com.example.vnollxonlinejudge.utils.DateTimeUtils.BEIJING_ZONE;
import static com.example.vnollxonlinejudge.utils.DateTimeUtils.format;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompetitionAccessServiceImplTest {

    @Mock
    private CompetitionMapper competitionMapper;

    @Mock
    private RedisService redisService;

    private CompetitionAccessServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CompetitionAccessServiceImpl(competitionMapper, redisService);
    }

    @Test
    void confirmRejectsInvalidArguments() {
        assertThatThrownBy(() -> service.confirm(null, "p", 1L)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.confirm(1L, "p", null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void confirmRejectsMissingCompetition() {
        when(competitionMapper.selectById(1L)).thenReturn(null);
        assertThatThrownBy(() -> service.confirm(1L, "p", 7L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void confirmDoesNothingWhenPasswordNotRequired() {
        when(competitionMapper.selectById(1L)).thenReturn(competition(false, "p"));

        service.confirm(1L, "p", 7L);

        verify(redisService, never()).setKeyOverwrite(anyString(), anyString(), anyLong());
    }

    @Test
    void confirmRejectsMissingPassword() {
        when(competitionMapper.selectById(1L)).thenReturn(competition(true, ""));
        assertThatThrownBy(() -> service.confirm(1L, "", 7L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void confirmRejectsWrongPassword() {
        when(competitionMapper.selectById(1L)).thenReturn(competition(true, "right"));

        assertThatThrownBy(() -> service.confirm(1L, "wrong", 7L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("密码错误");
        verify(redisService, never()).setKeyOverwrite(anyString(), anyString(), anyLong());
    }

    @Test
    void confirmStoresHashedPasswordWithBoundedTtl() {
        when(competitionMapper.selectById(1L)).thenReturn(competition(true, "right"));
        when(redisService.setKeyOverwrite(anyString(), anyString(), anyLong())).thenReturn(true);

        service.confirm(1L, "right", 7L);

        ArgumentCaptor<String> value = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Long> ttl = ArgumentCaptor.forClass(Long.class);
        verify(redisService).setKeyOverwrite(eq("competition:access:1:7"), value.capture(), ttl.capture());
        assertThat(value.getValue()).isEqualTo(sha256("right"));
        assertThat(ttl.getValue()).isBetween(3600L, 7 * 24 * 3600L);
    }

    @Test
    void confirmFailsClosedWhenRedisWriteFails() {
        when(competitionMapper.selectById(1L)).thenReturn(competition(true, "right"));
        when(redisService.setKeyOverwrite(anyString(), anyString(), anyLong())).thenReturn(false);

        assertThatThrownBy(() -> service.confirm(1L, "right", 7L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void hasAccessMatchesStoredHashAndInvalidatesOnPasswordChange() {
        Competition current = competition(true, "right");
        when(competitionMapper.selectById(1L)).thenReturn(current);
        when(redisService.getValueByKey("competition:access:1:7")).thenReturn(sha256("right"));

        assertThat(service.hasAccess(1L, 7L)).isTrue();
        assertThat(service.hasAccess(competition(true, "changed"), 7L)).isFalse();
        assertThat(service.hasAccess(competition(true, "right"), null)).isFalse();
    }

    @Test
    void hasAccessAllowsNoPasswordCompetition() {
        Competition competition = competition(false, null);
        assertThat(service.hasAccess(competition, null)).isTrue();
        assertThat(service.hasAccess((Competition) null, 7L)).isFalse();
        assertThat(service.hasAccess(0L, null)).isTrue();
    }

    @Test
    void requireAccessEnforcesUidAndVerifiedPassword() {
        Competition competition = competition(true, "right");
        when(competitionMapper.selectById(1L)).thenReturn(competition);
        when(redisService.getValueByKey("competition:access:1:7")).thenReturn(sha256("right"));

        assertThat(service.requireAccess(0L, null)).isNull();
        assertThat(service.requireAccess(1L, 7L)).isSameAs(competition);
        assertThatThrownBy(() -> service.requireAccess(1L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("登录");
        assertThatThrownBy(() -> service.requireAccess(1L, 8L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("密码");
    }

    private Competition competition(boolean needPassword, String password) {
        return Competition.builder()
                .id(1L)
                .needPassword(needPassword)
                .password(password)
                .beginTime(format(LocalDateTime.now(BEIJING_ZONE).minusHours(1)))
                .endTime(format(LocalDateTime.now(BEIJING_ZONE).plusHours(2)))
                .participantType("INDIVIDUAL")
                .build();
    }

    private String sha256(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
