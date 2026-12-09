package com.ska1lab.notes.service;

import com.ska1lab.notes.dto.AiDto.StreamEvent;
import com.ska1lab.notes.dto.NoteDto.SaveRequest;
import com.ska1lab.notes.entity.Note;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 供 Spring AI Function Calling 调用的笔记复习工具集。
 * 按请求实例化并绑定 userId，避免在流式异步线程中依赖 ThreadLocal。
 */
public class NoteTools {

    private final NoteService noteService;
    private final Long userId;
    private final Consumer<StreamEvent> eventNotifier;

    public NoteTools(NoteService noteService, Long userId, Consumer<StreamEvent> eventNotifier) {
        this.noteService = noteService;
        this.userId = userId;
        this.eventNotifier = eventNotifier;
    }

    @Tool(description = "查询当前用户的复习笔记列表，返回每篇笔记的id、标题、分类、是否已掌握以及复习次数")
    public List<Map<String, Object>> listMyNotes() {
        List<Note> notes = noteService.list(userId, null, null, null);
        notifyTool("listMyNotes", "查询了 " + notes.size() + " 篇笔记列表", false);
        return notes.stream().map(this::toBriefMap).toList();
    }

    @Tool(description = "按关键词搜索当前用户的笔记标题和正文，返回匹配的笔记摘要")
    public List<Map<String, Object>> searchMyNotes(
            @ToolParam(description = "搜索关键词，例如：自动装配、Sa-Token、事务") String keyword
    ) {
        List<Note> notes = noteService.list(userId, null, null, keyword);
        notifyTool("searchMyNotes", "关键词「" + keyword + "」命中 " + notes.size() + " 篇笔记", false);
        return notes.stream().map(n -> {
            Map<String, Object> item = toBriefMap(n);
            String plain = n.getPlainText() == null ? "" : n.getPlainText();
            item.put("snippet", plain.length() > 160 ? plain.substring(0, 160) + "..." : plain);
            return item;
        }).toList();
    }

    @Tool(description = "根据笔记ID获取笔记完整内容、已有摘要和复习状态")
    public Map<String, Object> getNoteDetail(
            @ToolParam(description = "笔记ID") Long noteId
    ) {
        Note note = noteService.getOwned(userId, noteId);
        notifyTool("getNoteDetail", "读取了笔记 #" + noteId + "《" + note.getTitle() + "》", false);
        Map<String, Object> map = toBriefMap(note);
        map.put("content", note.getContent());
        map.put("summary", note.getSummary());
        return map;
    }

    @Tool(description = "将整理好的复习摘要或重点提炼保存到指定ID的笔记中")
    public Map<String, Object> saveNoteSummary(
            @ToolParam(description = "目标笔记ID") Long noteId,
            @ToolParam(description = "要保存的简洁复习摘要文本") String summary
    ) {
        Note updated = noteService.saveSummary(userId, noteId, summary);
        notifyTool("saveNoteSummary", "已将摘要保存到笔记《" + updated.getTitle() + "》", true);
        return Map.of("success", true, "noteId", updated.getId(), "title", updated.getTitle());
    }

    @Tool(description = "更新指定笔记的掌握状态并记录一次复习打卡，mastered为true表示已掌握，false表示待复习")
    public Map<String, Object> markNoteMastered(
            @ToolParam(description = "目标笔记ID") Long noteId,
            @ToolParam(description = "是否已掌握：true 已掌握，false 待复习") boolean mastered
    ) {
        Note updated = noteService.markReview(userId, noteId, mastered);
        String statusText = Boolean.TRUE.equals(updated.getMastered()) ? "已掌握" : "待复习";
        notifyTool("markNoteMastered", "笔记《" + updated.getTitle() + "》标记为" + statusText + "（复习 " + updated.getReviewCount() + " 次）", true);
        return toBriefMap(updated);
    }

    @Tool(description = "根据整理好的知识点或答疑结论创建一篇新的复习笔记")
    public Map<String, Object> createStudyNote(
            @ToolParam(description = "新笔记标题") String title,
            @ToolParam(description = "笔记分类，例如：Spring Boot、Spring AI、Java") String category,
            @ToolParam(description = "Markdown格式的笔记正文") String content
    ) {
        Note created = noteService.create(userId, new SaveRequest(title, category, content, null, false));
        notifyTool("createStudyNote", "已创建新笔记 #" + created.getId() + "《" + created.getTitle() + "》", true);
        return toBriefMap(created);
    }

    private void notifyTool(String name, String detail, boolean mutated) {
        if (eventNotifier != null) {
            eventNotifier.accept(StreamEvent.tool(name, detail, mutated));
        }
    }

    private Map<String, Object> toBriefMap(Note note) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", note.getId());
        map.put("title", note.getTitle());
        map.put("category", note.getCategory());
        map.put("mastered", Boolean.TRUE.equals(note.getMastered()));
        map.put("reviewCount", note.getReviewCount() == null ? 0 : note.getReviewCount());
        return map;
    }
}
