package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.model.entity.Competition;

/**
 * 比赛密码的服务端验证凭证。密码验证成功后写入 Redis，由所有比赛内容接口统一校验。
 */
public interface CompetitionAccessService {

    /** 校验密码并写入访问凭证。 */
    void confirm(Long competitionId, String password, Long userId);

    /** 当前用户是否已通过该比赛的密码验证（无密码比赛恒为 true）。 */
    boolean hasAccess(Long competitionId, Long userId);

    /** 同上，复用已加载的比赛实体，避免重复查询。 */
    boolean hasAccess(Competition competition, Long userId);

    /** 校验访问权限，失败抛出业务异常；competitionId<=0 返回 null。 */
    Competition requireAccess(Long competitionId, Long userId);
}
