package com.example.vnollxonlinejudge.service;

public interface RedisService {
    void setKey(String key,String value,Long seconds);

    /**
     * 原子地写入键值：仅当键不存在时成功。
     * @return true 表示本次写入成功（键原先不存在）
     */
    boolean setIfAbsent(String key, String value, long seconds);

    /**
     * 覆盖写入键值（无论旧值是否存在），用于必须刷新值的场景。
     * @return true 表示写入成功
     */
    boolean setKeyOverwrite(String key, String value, long seconds);

    /**
     * 原子地读取并删除键值，用于一次性凭证。
     */
    String getAndDelete(String key);

    String getValueByKey(String key);
    Boolean checkKeyValue(String key,String value);
    Long getTtl(String key);
    boolean IsExists(String key);
    boolean tryLock(String lockKey,int expireTime);
    void deleteKey(String key);
    Long getTTL(String key);
}
