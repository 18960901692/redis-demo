package com.sygzcd.backend.controller;

import com.sygzcd.backend.service.TokenSessionService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final TokenSessionService tokenSessionService;

    AuthController(TokenSessionService tokenSessionService){
        this.tokenSessionService=tokenSessionService;
    }

    @PostMapping("/login")
    public String login(@RequestParam Long userId){
        return tokenSessionService.login(userId);
    }

    @GetMapping("/validate")
    public String validate(@RequestHeader("Authorization") String token){
        Long userId = tokenSessionService.validate(token);
        return userId==null?"invalid":"ok:user"+userId;

    }

    @PostMapping("/logout")
    public String logout(@RequestHeader("Authorization") String token) {
        tokenSessionService.logout(token);
        return "logged out";
    }
}
