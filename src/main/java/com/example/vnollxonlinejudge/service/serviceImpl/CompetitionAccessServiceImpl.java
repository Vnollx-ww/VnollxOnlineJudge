package com.example.vnollxonlinejudge.service.serviceImpl;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.CompetitionMapper;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.service.CompetitionAccessService;
import com.example.vnollxonlinejudge.service.RedisService;
import com.example.vnollxonlinejudge.utils.DateTimeUtils;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Objects;

@Service
public class CompetitionAccessServiceImpl implements CompetitionAccessService {

    private static final String ACCESS_KEY = "competition:access:%d:%d";
    private static final long MIN_TTL_SECONDS = 60 * 60L;
    private static final long MAX_TTL_SECONDS = 7 * 24 * 60 * 60L;
    private static final long GRACE_SECONDS = 2 * 60 * 60L;

    private final CompetitionMapper competitionMapper;
    private final RedisService redisService;

    public CompetitionAccessServiceImpl(CompetitionMapper competitionMapper, RedisService redisService) {
        this.competitionMapper = competitionMapper;
        this.redisService = redisService;
    }

    @Override
    public void confirm(Long competitionId, String password, Long userId) {
        if (competitionId == null || competitionId <= 0 || userId == null) {
            throw new BusinessException("请先登录后验证比赛密码");
        }
        Competition competition = competitionMapper.selectById(competitionId);
        if (competition == null) {
            throw new BusinessException("比赛不存在");
        }
        if (!Boolean.TRUE.equals(competition.getNeedPassword())) {
            return;
        }
        if (competition.getPassword() == null || competition.getPassword().isBlank()) {
            throw new BusinessException("比赛未设置密码，请联系管理员");
        }
        if (!constantTimeEquals(competition.getPassword(), password)) {
            throw new BusinessException("密码错误");
        }
        boolean saved = redisService.setKeyOverwrite(
                accessKey(competitionId, userId), sha256(password), accessTtlSeconds(competition));
        if (!saved) {
            throw new BusinessException("比赛验证服务暂不可用，请稍后重试");
        }
    }

    @Override
    public boolean hasAccess(Long competitionId, Long userId) {
        if (competitionId == null || competitionId <= 0) {
            return true;
        }
        return hasAccess(competitionMapper.selectById(competitionId), userId);
    }

    @Override
    public boolean hasAccess(Competition competition, Long userId) {
        if (competition == null) {
            return false;
        }
        if (!Boolean.TRUE.equals(competition.getNeedPassword())) {
            return true;
        }
        if (userId == null || competition.getPassword() == null || competition.getPassword().isBlank()) {
            return false;
        }
        String stored = redisService.getValueByKey(accessKey(competition.getId(), userId));
        return stored != null && constantTimeEquals(stored, sha256(competition.getPassword()));
    }

    @Override
    public Competition requireAccess(Long competitionId, Long userId) {
        if (competitionId == null || competitionId <= 0) {
            return null;
        }
        Competition competition = competitionMapper.selectById(competitionId);
        if (competition == null) {
            throw new BusinessException("比赛不存在");
        }
        if (!Boolean.TRUE.equals(competition.getNeedPassword())) {
            return competition;
        }
        if (userId == null) {
            throw new BusinessException("请先登录后参加本场比赛");
        }
        if (!hasAccess(competition, userId)) {
            throw new BusinessException("请输入比赛密码后访问");
        }
        return competition;
    }

    private String accessKey(Long competitionId, Long userId) {
        return String.format(ACCESS_KEY, competitionId, userId);
    }

    private long accessTtlSeconds(Competition competition) {
        long ttl = DateTimeUtils.secondsUntil(competition.getEndTime()) + GRACE_SECONDS;
        return Math.max(MIN_TTL_SECONDS, Math.min(MAX_TTL_SECONDS, ttl));
    }

    private boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(Objects.requireNonNullElse(value, "").getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new BusinessException("比赛密码校验失败");
        }
    }
}
