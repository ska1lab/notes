package com.ska1lab.notes.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.ska1lab.notes.common.Result;
import com.ska1lab.notes.dto.NoteDto.SaveRequest;
import com.ska1lab.notes.entity.Note;
import com.ska1lab.notes.service.MarkdownService;
import com.ska1lab.notes.service.MarkdownService.OutlineItem;
import com.ska1lab.notes.service.NoteService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 笔记管理控制层：所有接口均通过 Sa-Token 获取当前登录用户 ID 以保证数据隔离。
 */
@RestController
@RequestMapping("/api/notes")
public class NoteController {

    private final NoteService noteService;
    private final MarkdownService markdownService;

    public NoteController(NoteService noteService, MarkdownService markdownService) {
        this.noteService = noteService;
        this.markdownService = markdownService;
    }

    /** 条件查询当前用户的笔记列表（支持按分类、掌握状态和关键词检索） */
    @GetMapping
    public Result<List<Note>> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean mastered,
            @RequestParam(required = false) String keyword
    ) {
        long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(noteService.list(userId, category, mastered, keyword));
    }

    /** 获取当前用户已使用的全部笔记分类 */
    @GetMapping("/categories")
    public Result<List<String>> categories() {
        long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(noteService.listCategories(userId));
    }

    /** 获取单篇笔记详情 */
    @GetMapping("/{id}")
    public Result<Note> detail(@PathVariable Long id) {
        long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(noteService.getOwned(userId, id));
    }

    /** 提取指定笔记的 Markdown 标题大纲 */
    @GetMapping("/{id}/outline")
    public Result<List<OutlineItem>> outline(@PathVariable Long id) {
        long userId = StpUtil.getLoginIdAsLong();
        Note note = noteService.getOwned(userId, id);
        return Result.ok(markdownService.buildOutline(note.getContent()));
    }

    /** 新建笔记 */
    @PostMapping
    public Result<Note> create(@Valid @RequestBody SaveRequest request) {
        long userId = StpUtil.getLoginIdAsLong();
        return Result.ok("笔记已创建", noteService.create(userId, request));
    }

    /** 更新笔记标题、分类、正文或状态 */
    @PutMapping("/{id}")
    public Result<Note> update(@PathVariable Long id, @Valid @RequestBody SaveRequest request) {
        long userId = StpUtil.getLoginIdAsLong();
        return Result.ok("笔记已更新", noteService.update(userId, id, request));
    }

    /** 记录一次复习打卡并可选更新掌握状态 */
    @PatchMapping("/{id}/review")
    public Result<Note> markReview(
            @PathVariable Long id,
            @RequestParam(required = false) Boolean mastered
    ) {
        long userId = StpUtil.getLoginIdAsLong();
        return Result.ok("复习状态已更新", noteService.markReview(userId, id, mastered));
    }

    /** 删除笔记 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        long userId = StpUtil.getLoginIdAsLong();
        noteService.delete(userId, id);
        return Result.ok("笔记已删除", null);
    }
}
