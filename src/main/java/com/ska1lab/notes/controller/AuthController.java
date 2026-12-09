package com.ska1lab.notes.controller;

import com.ska1lab.notes.common.Result;
import com.ska1lab.notes.dto.AuthDto.LoginRequest;
import com.ska1lab.notes.dto.AuthDto.RegisterRequest;
import com.ska1lab.notes.dto.AuthDto.UserInfo;
import com.ska1lab.notes.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户认证控制层：提供登录、注册、当前用户查询与退出接口。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** 账号密码登录，签发 Sa-Token */
    @PostMapping("/login")
    public Result<UserInfo> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok("登录成功", authService.login(request));
    }

    /** 注册新用户并自动登录 */
    @PostMapping("/register")
    public Result<UserInfo> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok("注册成功", authService.register(request));
    }

    /** 获取当前已登录用户信息 */
    @GetMapping("/me")
    public Result<UserInfo> me() {
        return Result.ok(authService.currentUser());
    }

    /** 退出当前会话 */
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.ok("已退出登录", null);
    }
}
