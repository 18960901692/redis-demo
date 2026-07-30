package com.sygzcd.backend.service;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@Service
public class DistributedLockService {
    private final RedisTemplate<String,Object> redisTemplate;

    public DistributedLockService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    private  final RedisScript<Long> UNLOCK_SCRIPT= new DefaultRedisScript<>(
            """
            if redis.call('get',KEYS[1])==ARGV[1] then 
                return redis.call('del', KEYS[1]) 
            else 
                return 0
            end
            """,Long.class
    );

    // 看门狗：持有锁期间定时续期，避免"锁超时但业务没跑完"
    private final ScheduledExecutorService watchdog = Executors.newScheduledThreadPool(4);
    private final ConcurrentHashMap<String, String> heldLocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ScheduledFuture<?>> watchdogs = new ConcurrentHashMap<>();


    /**
     * 尝试加锁（SET key value NX EX）
     * @return 成功返回唯一 lockValue（释放时必须回传），失败返回 null
     */
    public String tryLock(String lockKey, long expireSeconds) {
        String lockValue = UUID.randomUUID().toString();
        Boolean ok = redisTemplate.opsForValue()
                .setIfAbsent("lock:" + lockKey, lockValue, expireSeconds, TimeUnit.SECONDS);
        if (Boolean.TRUE.equals(ok)) {
            heldLocks.put(lockKey, lockValue);
            // 看门狗：每 expire/3 秒续期一次，直到主动 unlock
            long period = Math.max(1, expireSeconds / 3);
            ScheduledFuture<?> future = watchdog.scheduleAtFixedRate(() -> {
                if (heldLocks.containsKey(lockKey)) {
                    redisTemplate.expire("lock:" + lockKey, expireSeconds, TimeUnit.SECONDS);
                }
            }, period, period, TimeUnit.SECONDS);
            watchdogs.put(lockKey, future);
            return lockValue;
        }
        return null;
    }

    /** 释放锁：Lua 原子校验 value 后删除，并停掉看门狗 */
    public boolean unlock(String lockKey, String lockValue) {
        Long result = redisTemplate.execute(UNLOCK_SCRIPT,
                Collections.singletonList("lock:" + lockKey), lockValue);
        ScheduledFuture<?> f = watchdogs.remove(lockKey);
        if (f != null) f.cancel(false);
        heldLocks.remove(lockKey);
        return result != null && result == 1L;
    }

}
