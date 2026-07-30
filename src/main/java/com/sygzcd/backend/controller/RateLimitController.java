package com.sygzcd.backend.controller;


import com.sygzcd.backend.service.RateLimitService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class RateLimitController {

    private final RateLimitService rateLimitService;

    public RateLimitController(RateLimitService rateLimitService) {
        this.rateLimitService = rateLimitService;
    }

    @GetMapping("/hello")
    public String hello() {
        // 限制：同一 ip 每 10 秒最多 5 次
        String key = "ratelimit:ip:127.0.0.1";
        if (!rateLimitService.tryAcquire(key, 10, 5)) {
            return "429 Too Many Requests";
        }
        return "hello";
    }
}