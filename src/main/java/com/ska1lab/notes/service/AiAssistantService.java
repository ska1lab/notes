package com.ska1lab.notes.service;

import com.ska1lab.notes.dto.AiDto.ChatMessage;
import com.ska1lab.notes.dto.AiDto.ChatRequest;
import com.ska1lab.notes.dto.AiDto.StreamEvent;
import com.ska1lab.notes.entity.Note;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 复习助手业务层：基于 Spring AI ChatClient 实现流式答疑、笔记总结与 Function Calling 编排。
 */
@Service
public class AiAssistantService {

    private static final Logger log = LoggerFactory.getLogger(AiAssistantService.class);

    private final ChatClient chatClient;
    private final NoteService noteService;
    private final String modelName;

    public AiAssistantService(
            ChatClient.Builder chatClientBuilder,
            NoteService noteService,
            @Value("${spring.ai.openai.chat.model:auto/gpt-6-luna}") String modelName
    ) {
        this.chatClient = chatClientBuilder.build();
        this.noteService = noteService;
        this.modelName = modelName;
    }

    public String getModelName() {
        return modelName;
    }

    /**
     * 发起一次流式对话：将绑定笔记、划选片段和历史对话组装后调用大模型，并把工具调用轨迹与生成文本合并输出为 SSE。
     */
    public Flux<ServerSentEvent<StreamEvent>> streamChat(Long userId, ChatRequest request) {
        Note activeNote = null;
        if (request.noteId() != null) {
            activeNote = noteService.getOwned(userId, request.noteId());
        }

        String systemPrompt = buildSystemPrompt(activeNote, request.selectedText(), request.mode());
        List<Message> historyMessages = buildHistoryMessages(request.history());
        String userPrompt = buildUserPrompt(request.message(), request.mode(), activeNote);

        // 使用独立 Sink 收集 @Tool 触发的实时事件，再与模型流式文本合并推向前端
        Sinks.Many<StreamEvent> toolSink = Sinks.many().unicast().onBackpressureBuffer();
        NoteTools tools = new NoteTools(noteService, userId, toolSink::tryEmitNext);

        Flux<StreamEvent> contentFlux = chatClient.prompt()
                .system(systemPrompt)
                .messages(historyMessages)
                .user(userPrompt)
                .tools(tools)
                .stream()
                .content()
                .filter(chunk -> chunk != null && !chunk.isEmpty())
                .map(StreamEvent::token)
                // 文本流结束或异常中断时同步关闭工具事件流，避免 Flux.merge 一直挂起
                .doFinally(sig -> toolSink.tryEmitComplete());

        return Flux.merge(toolSink.asFlux(), contentFlux)
                .onErrorResume(ex -> {
                    log.warn("AI 流式调用失败: userId={}, error={}", userId, ex.getMessage());
                    toolSink.tryEmitComplete();
                    String errMsg = ex.getMessage() == null ? "大模型接口调用失败，请检查配置与服务状态" : ex.getMessage();
                    return Flux.just(StreamEvent.error("AI 调用失败：" + errMsg));
                })
                .concatWith(Flux.just(StreamEvent.done()))
                .map(event -> ServerSentEvent.<StreamEvent>builder()
                        .event(event.type())
                        .data(event)
                        .build());
    }

    /** 拼装系统提示词：注入当前笔记上下文、划选文本和总结模式指令 */
    private String buildSystemPrompt(Note note, String selectedText, String mode) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一个简洁、耐心的「课程笔记复习助手」，使用中文回答学习问题。\n");
        sb.append("你可以使用提供的笔记工具来查询笔记、搜索内容、保存复习摘要、标记掌握状态或创建新笔记。\n");
        sb.append("注意：只有当用户需要查询其他笔记、保存摘要、标记复习状态或新建笔记时才调用对应工具；常规解释直接基于当前笔记作答即可。\n\n");

        if (note != null) {
            sb.append("【当前选定的笔记上下文】\n");
            sb.append("- 笔记ID: ").append(note.getId()).append("\n");
            sb.append("- 标题: ").append(note.getTitle()).append("\n");
            sb.append("- 分类: ").append(note.getCategory()).append("\n");
            sb.append("- 掌握状态: ").append(Boolean.TRUE.equals(note.getMastered()) ? "已掌握" : "待复习").append("\n");
            sb.append("- 笔记正文:\n").append(truncate(note.getContent(), 6000)).append("\n\n");
        }

        if (selectedText != null && !selectedText.isBlank()) {
            sb.append("【用户在笔记中划选的重点片段】\n");
            sb.append(truncate(selectedText.trim(), 2000)).append("\n");
            sb.append("请优先围绕这段划选内容进行针对性解释、举例或延伸说明。\n\n");
        }

        if ("summary".equalsIgnoreCase(mode)) {
            sb.append("【本次任务模式：笔记总结】\n");
            sb.append("请用清晰的 Markdown 要点提炼核心概念、关键结论与易错点；");
            if (note != null) {
                sb.append("总结完成后，主动调用 saveNoteSummary 工具将一份简明摘要保存到笔记ID ").append(note.getId()).append(" 中。");
            }
        }
        return sb.toString();
    }

    private String buildUserPrompt(String rawMessage, String mode, Note note) {
        if (rawMessage == null || rawMessage.isBlank()) {
            if ("summary".equalsIgnoreCase(mode)) {
                return note == null ? "请帮我总结笔记内容。" : "请帮我总结当前笔记《" + note.getTitle() + "》并保存摘要。";
            }
            throw new IllegalArgumentException("提问内容不能为空");
        }
        return rawMessage.trim();
    }

    /** 仅保留最近 10 条历史对话并转换为 Spring AI Message，控制上下文长度 */
    private List<Message> buildHistoryMessages(List<ChatMessage> history) {
        List<Message> messages = new ArrayList<>();
        if (history == null || history.isEmpty()) {
            return messages;
        }
        int start = Math.max(0, history.size() - 10);
        for (int i = start; i < history.size(); i++) {
            ChatMessage msg = history.get(i);
            if (msg == null || msg.content() == null || msg.content().isBlank()) {
                continue;
            }
            if ("assistant".equalsIgnoreCase(msg.role())) {
                messages.add(new AssistantMessage(msg.content()));
            } else {
                messages.add(new UserMessage(msg.content()));
            }
        }
        return messages;
    }

    private String truncate(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text == null ? "" : text;
        }
        return text.substring(0, maxLen) + "\n...(内容过长已截断)";
    }
}
