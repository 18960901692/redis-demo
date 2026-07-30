package com.sygzcd.backend.controller;

import com.sygzcd.backend.service.DistributedLockService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/seckill")
public class SeckillController {

    private final DistributedLockService lockService;
    private final RedisTemplate<String, Object> redisTemplate;

    public SeckillController(DistributedLockService lockService,
                             RedisTemplate<String, Object> redisTemplate) {
        this.lockService = lockService;
        this.redisTemplate = redisTemplate;
    }

    @PostMapping("/buy")
    public String buy(@RequestParam String productId) {
        String lockKey = "seckill:" + productId;
        String lockValue = lockService.tryLock(lockKey, 10);
        if (lockValue == null) {
            return "系统繁忙，请重试";
        }
        try {
            // 扣库存（分布式下用锁保护；单节点用 Redis 原子 DECR 即可）
            Long stock = redisTemplate.opsForValue().decrement("seckill:stock:" + productId);
            if (stock != null && stock >= 0) {
                return "抢购成功，剩余库存：" + stock;
            } else {
                redisTemplate.opsForValue().increment("seckill:stock:" + productId); // 回补
                return "库存不足";
            }
        } finally {
            lockService.unlock(lockKey, lockValue); // 必须 finally 释放
        }
    }
}