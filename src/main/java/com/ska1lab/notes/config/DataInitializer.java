package com.ska1lab.notes.config;

import com.ska1lab.notes.dto.NoteDto.SaveRequest;
import com.ska1lab.notes.entity.User;
import com.ska1lab.notes.mapper.UserMapper;
import com.ska1lab.notes.service.AuthService;
import com.ska1lab.notes.service.NoteService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 应用启动初始化器：当数据库尚未存在任何用户时，自动写入演示账号与示例笔记。
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private final UserMapper userMapper;
    private final NoteService noteService;

    public DataInitializer(UserMapper userMapper, NoteService noteService) {
        this.userMapper = userMapper;
        this.noteService = noteService;
    }

    @Override
    public void run(ApplicationArguments args) {
        // 仅在首次空库启动时执行初始化，避免重复插入演示数据
        Long count = userMapper.selectCount(null);
        if (count != null && count > 0) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        User demo = new User();
        demo.setUsername("demo");
        demo.setPasswordHash(AuthService.hashPassword("123456"));
        demo.setNickname("演示同学");
        demo.setCreatedAt(now);
        demo.setUpdatedAt(now);
        userMapper.insert(demo);

        noteService.create(demo.getId(), new SaveRequest(
                "Spring Boot 4 自动装配与模块化",
                "Spring Boot",
                """
                # Spring Boot 4 核心复习要点

                ## 1. 自动装配机制
                - `@SpringBootApplication` 核心组合了 `@SpringBootConfiguration`、`@EnableAutoConfiguration` 与 `@ComponentScan`。
                - Spring Boot 启动时通过读取 `AutoConfiguration.imports` 加载候选配置类，再由 `@ConditionalOnClass`、`@ConditionalOnMissingBean` 等条件注解决定是否注册 Bean。

                ## 2. Boot 4 模块化变化
                - WebMVC 从原先的 `spring-boot-starter-web` 拆分为更聚焦的 `spring-boot-starter-webmvc`。
                - 测试启动器也对应拆分为 `spring-boot-starter-webmvc-test` 等独立模块。
                """,
                null,
                false
        ));

        noteService.create(demo.getId(), new SaveRequest(
                "Spring AI ChatClient 与 Function Calling",
                "Spring AI",
                """
                # Spring AI 2.x 复习笔记

                ## 1. 流式对话
                - 通过注入 `ChatClient.Builder` 构建客户端，调用 `.prompt().system(...).user(...).stream().content()` 返回 `Flux<String>`。
                - 后端结合 Spring MVC `ServerSentEvent` 可实现前端打字机式流式答疑。

                ## 2. Function Calling（Tool Calling）
                - 使用 `@Tool` 标注方法、用 `@ToolParam` 描述参数，即可把 Java 业务方法暴露给大模型。
                - 当用户要求“保存摘要”“标记已掌握”或“查找某篇笔记”时，大模型会自动触发工具调用并把结果融入最终回答。
                """,
                null,
                false
        ));

        noteService.create(demo.getId(), new SaveRequest(
                "Sa-Token 登录鉴权流程",
                "Java Web",
                """
                # Sa-Token 鉴权笔记

                ## 核心 API
                1. 登录校验通过后执行 `StpUtil.login(userId)`，系统生成 Token 并返回给前端。
                2. 前端后续请求通过请求头 `satoken` 携带令牌。
                3. 在 `WebMvcConfigurer` 中注册 `SaInterceptor`，对 `/api/**` 统一执行 `StpUtil.checkLogin()`，放行登录与注册接口。
                4. 退出登录时调用 `StpUtil.logout()` 清理当前会话。
                """,
                "核心 API：StpUtil.login 登录签发 Token，SaInterceptor 拦截 /api/** 做 checkLogin，退出调用 logout。",
                true
        ));
    }
}
