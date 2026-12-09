package com.ska1lab.notes.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.ska1lab.notes.common.Result;
import com.ska1lab.notes.dto.AiDto.ChatRequest;
import com.ska1lab.notes.dto.AiDto.StreamEvent;
import com.ska1lab.notes.service.AiAssistantService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.Map;

/**
 * AI 复习助手控制层：暴露当前模型信息与 SSE 流式问答接口。
 */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiAssistantService aiAssistantService;

    public AiController(AiAssistantService aiAssistantService) {
        this.aiAssistantService = aiAssistantService;
    }

    /** 查询当前后端配置的模型名称，供前端状态展示 */
    @GetMapping("/info")
    public Result<Map<String, String>> info() {
        return Result.ok(Map.of("model", aiAssistantService.getModelName()));
    }

    /** 基于选定笔记与划词内容进行 SSE 流式答疑或笔记总结（支持 Function Calling） */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<StreamEvent>> streamChat(@Valid @RequestBody ChatRequest request) {
        long userId = StpUtil.getLoginIdAsLong();
        return aiAssistantService.streamChat(userId, request);
    }
}
