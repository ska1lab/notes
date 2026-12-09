package com.ska1lab.notes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ska1lab.notes.dto.AuthDto.LoginRequest;
import com.ska1lab.notes.dto.AuthDto.RegisterRequest;
import com.ska1lab.notes.dto.AuthDto.UserInfo;
import com.ska1lab.notes.entity.User;
import com.ska1lab.notes.mapper.UserMapper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

/**
 * 用户认证业务层：负责注册、登录、Sa-Token 会话管理与加盐 SHA-256 密码校验。
 */
@Service
public class AuthService {

    private final UserMapper userMapper;

    public AuthService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    /** 注册新用户并自动签发 Sa-Token 登录态 */
    public UserInfo register(RegisterRequest request) {
        String username = request.username().trim();
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
        if (exists != null && exists > 0) {
            throw new IllegalArgumentException("用户名已存在：" + username);
        }

        LocalDateTime now = LocalDateTime.now();
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(hashPassword(request.password()));
        String nickname = (request.nickname() == null || request.nickname().isBlank())
                ? username
                : request.nickname().trim();
        user.setNickname(nickname);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userMapper.insert(user);

        StpUtil.login(user.getId());
        return toUserInfo(user);
    }

    /** 校验账号与密码后完成 Sa-Token 会话登录 */
    public UserInfo login(LoginRequest request) {
        String username = request.username().trim();
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
        if (user == null || !matchesPassword(request.password(), user.getPasswordHash())) {
            throw new IllegalArgumentException("用户名或密码错误");
        }

        StpUtil.login(user.getId());
        return toUserInfo(user);
    }

    /** 查询当前登录用户的脱敏信息 */
    public UserInfo currentUser() {
        long userId = StpUtil.getLoginIdAsLong();
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("当前用户不存在");
        }
        return toUserInfo(user);
    }

    /** 注销当前用户会话 */
    public void logout() {
        StpUtil.logout();
    }

    /** 生成随机盐值并计算 SHA-256，返回 "salt:hash" 格式避免引入重型安全框架 */
    public static String hashPassword(String rawPassword) {
        String salt = UUID.randomUUID().toString().replace("-", "");
        return salt + ":" + sha256(salt + rawPassword);
    }

    /** 校验明文密码与已存储的加盐哈希是否一致 */
    public static boolean matchesPassword(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null || !storedHash.contains(":")) {
            return false;
        }
        String[] parts = storedHash.split(":", 2);
        return sha256(parts[0] + rawPassword).equals(parts[1]);
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("当前环境不支持 SHA-256", ex);
        }
    }

    private UserInfo toUserInfo(User user) {
        return new UserInfo(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                StpUtil.getTokenName(),
                StpUtil.getTokenValue()
        );
    }
}
