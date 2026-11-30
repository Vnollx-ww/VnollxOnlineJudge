package com.example.vnollxonlinejudge.service;

/**
 * WebSocket 一次性握手凭证。
 */
public interface WsTicketService {

    /** 签发 60 秒有效、只能消费一次的 ticket。competitionId 非空时要求已通过比赛访问校验。 */
    String issue(Long userId, Long competitionId);

    /** 原子消费 ticket，返回绑定的 userId；无效或过期返回 null。 */
    Long consume(String ticket);
}
