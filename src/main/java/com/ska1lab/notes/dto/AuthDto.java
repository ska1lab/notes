package com.ska1lab.notes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 认证模块请求与脱敏响应模型。
 */
public final class AuthDto {

    private AuthDto() {
    }

    /** 登录请求参数 */
    public record LoginRequest(
            @NotBlank(message = "用户名不能为空")
            String username,
            @NotBlank(message = "密码不能为空")
            String password
    ) {
    }

    /** 注册请求参数 */
    public record RegisterRequest(
            @NotBlank(message = "用户名不能为空")
            @Size(min = 3, max = 32, message = "用户名长度需在 3 到 32 个字符之间")
            String username,
            @NotBlank(message = "密码不能为空")
            @Size(min = 6, max = 64, message = "密码长度至少 6 位")
            String password,
            @Size(max = 32, message = "昵称不能超过 32 个字符")
            String nickname
    ) {
    }

    /** 返回给前端的当前登录用户脱敏信息与 Sa-Token 令牌 */
    public record UserInfo(
            Long id,
            String username,
            String nickname,
            String tokenName,
            String tokenValue
    ) {
    }
}
