package com.ska1lab.notes.dto;

import java.util.List;

/**
 * AI 复习助手对话请求与 SSE 流式事件模型。
 */
public final class AiDto {

    private AiDto() {
    }

    /** 前端传入的单轮历史对话消息 */
    public record ChatMessage(String role, String content) {
    }

    /** AI 流式提问请求：支持绑定笔记 ID、划选片段、模式（qa/summary）及历史上下文 */
    public record ChatRequest(
            Long noteId,
            String selectedText,
            String message,
            String mode,
            List<ChatMessage> history
    ) {
    }

    /**
     * 推送给前端的 SSE 事件载体。
     * type 取值：token（文本分片）、tool（工具调用轨迹）、done（结束）、error（异常）。
     */
    public record StreamEvent(
            String type,
            String content,
            String toolName,
            String detail,
            boolean mutated
    ) {
        public static StreamEvent token(String content) {
            return new StreamEvent("token", content, null, null, false);
        }

        public static StreamEvent tool(String toolName, String detail, boolean mutated) {
            return new StreamEvent("tool", null, toolName, detail, mutated);
        }

        public static StreamEvent done() {
            return new StreamEvent("done", null, null, null, false);
        }

        public static StreamEvent error(String message) {
            return new StreamEvent("error", message, null, null, false);
        }
    }
}
