package com.example.vnollxonlinejudge.service.serviceImpl;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.service.CompetitionAccessService;
import com.example.vnollxonlinejudge.service.RedisService;
import com.example.vnollxonlinejudge.service.WsTicketService;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class WsTicketServiceImpl implements WsTicketService {

    private static final String TICKET_KEY = "ws:ticket:%s";
    private static final long TICKET_TTL_SECONDS = 60L;

    private final RedisService redisService;
    private final CompetitionAccessService competitionAccessService;

    public WsTicketServiceImpl(RedisService redisService, CompetitionAccessService competitionAccessService) {
        this.redisService = redisService;
        this.competitionAccessService = competitionAccessService;
    }

    @Override
    public String issue(Long userId, Long competitionId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        if (competitionId != null && competitionId > 0) {
            competitionAccessService.requireAccess(competitionId, userId);
        }
        for (int i = 0; i < 3; i++) {
            String ticket = UUID.randomUUID().toString().replace("-", "");
            if (redisService.setIfAbsent(ticketKey(ticket), String.valueOf(userId), TICKET_TTL_SECONDS)) {
                return ticket;
            }
        }
        throw new BusinessException("WebSocket 凭证签发失败，请稍后重试");
    }

    @Override
    public Long consume(String ticket) {
        if (ticket == null || ticket.isBlank()) {
            return null;
        }
        String userId = redisService.getAndDelete(ticketKey(ticket));
        if (userId == null || userId.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(userId);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String ticketKey(String ticket) {
        return String.format(TICKET_KEY, ticket);
    }
}
