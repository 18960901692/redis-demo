package com.sygzcd.backend.service;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class TokenSessionService {
    private final RedisTemplate<String,Object> redisTemplate;
    private static final long Token_TTL=30;
    TokenSessionService(RedisTemplate redisTemplate){
        this.redisTemplate=redisTemplate;
    }

    public String login(Long userId){
        String token= UUID.randomUUID().toString().replace("-","");
        redisTemplate.opsForValue().set("token:"+token,userId,Token_TTL, TimeUnit.MINUTES);

        return token;
    }

    public Long validate(String token){
        Object userId=redisTemplate.opsForValue().get("token:"+token);
        if(userId!=null){
            return Long.valueOf(userId.toString());
        }
        return null;
    }

    public void logout(String token){
        redisTemplate.delete("token:"+token);
    }
}
