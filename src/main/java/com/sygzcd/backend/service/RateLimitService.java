package com.sygzcd.backend.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.UUID;

@Service
public class RateLimitService {

    private final StringRedisTemplate redisTemplate;

    // 滑动窗口限流 Lua：移除窗口外记录 -> 计数 -> 未超阈值才写入
    private static final RedisScript<Long> SLIDING_WINDOW_SCRIPT = new DefaultRedisScript<>(
            "redis.call('ZREMRANGEBYSCORE', KEYS[1], 0, ARGV[1] - ARGV[2]) " +
                    "local cnt = redis.call('ZCARD', KEYS[1]) " +
                    "if cnt < tonumber(ARGV[3]) then " +
                    "  redis.call('ZADD', KEYS[1], ARGV[1], ARGV[4]) " +
                    "  redis.call('EXPIRE', KEYS[1], ARGV[5]) " +
                    "  return 1 " +
                    "else " +
                    "  return 0 " +
                    "end", Long.class);

    public RateLimitService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 滑动窗口限流
     * @param key       限流维度，如 "ratelimit:ip:127.0.0.1" 或 "ratelimit:user:1001"
     * @param windowSec 窗口大小（秒）
     * @param maxCount  窗口内最大请求数
     * @return true=放行, false=限流拦截
     */
    public boolean tryAcquire(String key, int windowSec, int maxCount) {
        long now = System.currentTimeMillis();
        Long result = redisTemplate.execute(SLIDING_WINDOW_SCRIPT,
                Collections.singletonList(key),
                String.valueOf(now),                 // ARGV[1] 当前时间戳(ms)
                String.valueOf(windowSec * 1000L),   // ARGV[2] 窗口(ms)
                String.valueOf(maxCount),            // ARGV[3] 最大次数
                UUID.randomUUID().toString(),        // ARGV[4] 本次请求唯一标识
                String.valueOf(windowSec));          // ARGV[5] 过期时间(秒)
        return result != null && result == 1L;
    }
}