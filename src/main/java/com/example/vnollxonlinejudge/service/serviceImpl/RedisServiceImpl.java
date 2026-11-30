package com.example.vnollxonlinejudge.service.serviceImpl;


import com.example.vnollxonlinejudge.service.RedisService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class RedisServiceImpl implements RedisService {
    private static final Logger logger = LoggerFactory.getLogger(RedisService.class);
    private final StringRedisTemplate stringRedisTemplate;

    @Autowired
    public RedisServiceImpl(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }
    @Override
    public void setKey(String key, String value, Long seconds) {
        try {
            if (Boolean.FALSE.equals(stringRedisTemplate.hasKey(key))) {
                stringRedisTemplate.opsForValue().set(key, value, seconds, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            logger.error("设置键值异常", e);
        }
    }

    @Override
    public boolean setIfAbsent(String key, String value, long seconds) {
        if (seconds <= 0) {
            return false;
        }
        try {
            Boolean success = stringRedisTemplate.opsForValue()
                    .setIfAbsent(key, value, seconds, TimeUnit.SECONDS);
            return Boolean.TRUE.equals(success);
        } catch (Exception e) {
            logger.error("设置键值(仅不存在时)异常", e);
            return false;
        }
    }

    @Override
    public boolean setKeyOverwrite(String key, String value, long seconds) {
        if (seconds <= 0) {
            return false;
        }
        try {
            stringRedisTemplate.opsForValue().set(key, value, seconds, TimeUnit.SECONDS);
            return true;
        } catch (Exception e) {
            logger.error("覆盖设置键值异常", e);
            return false;
        }
    }

    @Override
    public String getAndDelete(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        try {
            return stringRedisTemplate.opsForValue().getAndDelete(key);
        } catch (Exception e) {
            logger.error("原子读取并删除键值异常", e);
            return null;
        }
    }

    @Override
    public String getValueByKey(String key) {
        try {
            return stringRedisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            logger.error("获取键值异常", e);
            return null;
        }
    }

    @Override
    public Boolean checkKeyValue(String key, String value) {
        try {
            if (Boolean.FALSE.equals(stringRedisTemplate.hasKey(key))) {
                return false;
            }
            String storedValue = stringRedisTemplate.opsForValue().get(key);
            return value.equals(storedValue);
        } catch (Exception e) {
            logger.error("检查键值异常", e);
            return false;
        }
    }

    @Override
    public Long getTtl(String key) {
        try {
            return stringRedisTemplate.getExpire(key, TimeUnit.SECONDS);
        } catch (Exception e) {
            logger.error("获取TTL异常", e);
            return -1L;
        }
    }

    @Override
    public boolean IsExists(String key) {
        try {
            return Boolean.TRUE.equals(stringRedisTemplate.hasKey(key));
        } catch (Exception e) {
            logger.error("检查键是否存在异常", e);
            return false;
        }
    }

    @Override
    public boolean tryLock(String lockKey, int expireTime) {
        String requestId = UUID.randomUUID().toString();
        try {
            Boolean success = stringRedisTemplate.opsForValue().setIfAbsent(lockKey, requestId, expireTime, TimeUnit.MILLISECONDS);
            return Boolean.TRUE.equals(success);
        } catch (Exception e) {
            logger.error("尝试获取锁异常", e);
            return false;
        }
    }

    @Override
    public void deleteKey(String key) {
        try {
            stringRedisTemplate.delete(key);
        } catch (Exception e) {
            logger.error("删除键异常", e);
        }
    }

    @Override
    public Long getTTL(String key) {
        return stringRedisTemplate.getExpire(key, TimeUnit.SECONDS);
    }
}
