package com.ska1lab.notes.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ska1lab.notes.dto.NoteDto.SaveRequest;
import com.ska1lab.notes.entity.Note;
import com.ska1lab.notes.mapper.NoteMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 笔记业务层：负责笔记 CRUD、复习打卡、摘要持久化及所属权校验。
 */
@Service
public class NoteService {

    private final NoteMapper noteMapper;
    private final MarkdownService markdownService;

    public NoteService(NoteMapper noteMapper, MarkdownService markdownService) {
        this.noteMapper = noteMapper;
        this.markdownService = markdownService;
    }

    /** 按分类、掌握状态和关键词筛选当前用户笔记，按最近更新时间倒序返回 */
    public List<Note> list(Long userId, String category, Boolean mastered, String keyword) {
        LambdaQueryWrapper<Note> wrapper = new LambdaQueryWrapper<Note>()
                .eq(Note::getUserId, userId)
                .orderByDesc(Note::getUpdatedAt)
                .orderByDesc(Note::getId);

        if (category != null && !category.isBlank()) {
            wrapper.eq(Note::getCategory, category.trim());
        }
        if (mastered != null) {
            wrapper.eq(Note::getMastered, mastered);
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            // 检索正文时匹配去格式后的 plainText，避免 Markdown 标记符号干扰匹配
            wrapper.and(w -> w.like(Note::getTitle, kw).or().like(Note::getPlainText, kw));
        }
        return noteMapper.selectList(wrapper);
    }

    /** 汇总当前用户下所有非空分类名称 */
    public List<String> listCategories(Long userId) {
        return noteMapper.selectList(new LambdaQueryWrapper<Note>()
                        .select(Note::getCategory)
                        .eq(Note::getUserId, userId))
                .stream()
                .map(Note::getCategory)
                .filter(c -> c != null && !c.isBlank())
                .distinct()
                .sorted()
                .toList();
    }

    /** 校验笔记是否存在且属于当前用户，防止越权读写 */
    public Note getOwned(Long userId, Long noteId) {
        Note note = noteMapper.selectOne(new LambdaQueryWrapper<Note>()
                .eq(Note::getId, noteId)
                .eq(Note::getUserId, userId));
        if (note == null) {
            throw new IllegalArgumentException("未找到编号为 " + noteId + " 的笔记");
        }
        return note;
    }

    /** 创建笔记并同步生成纯文本索引 */
    public Note create(Long userId, SaveRequest request) {
        LocalDateTime now = LocalDateTime.now();
        Note note = new Note();
        note.setUserId(userId);
        applySaveFields(note, request);
        if (note.getMastered() == null) {
            note.setMastered(false);
        }
        note.setReviewCount(0);
        note.setCreatedAt(now);
        note.setUpdatedAt(now);
        noteMapper.insert(note);
        return noteMapper.selectById(note.getId());
    }

    /** 更新已有笔记内容并刷新纯文本索引 */
    public Note update(Long userId, Long noteId, SaveRequest request) {
        Note note = getOwned(userId, noteId);
        applySaveFields(note, request);
        note.setUpdatedAt(LocalDateTime.now());
        noteMapper.updateById(note);
        return noteMapper.selectById(note.getId());
    }

    /** 累计一次复习次数，并按需更新掌握状态 */
    public Note markReview(Long userId, Long noteId, Boolean mastered) {
        Note note = getOwned(userId, noteId);
        LocalDateTime now = LocalDateTime.now();
        int currentCount = note.getReviewCount() == null ? 0 : note.getReviewCount();
        note.setReviewCount(currentCount + 1);
        note.setLastReviewAt(now);
        if (mastered != null) {
            note.setMastered(mastered);
        }
        note.setUpdatedAt(now);
        noteMapper.updateById(note);
        return noteMapper.selectById(note.getId());
    }

    /** 保存 AI 生成的复习摘要（可由人工编辑或 AI Function Calling 触发） */
    public Note saveSummary(Long userId, Long noteId, String summary) {
        Note note = getOwned(userId, noteId);
        note.setSummary(summary == null ? "" : summary.trim());
        note.setUpdatedAt(LocalDateTime.now());
        noteMapper.updateById(note);
        return noteMapper.selectById(note.getId());
    }

    /** 删除归属当前用户的笔记 */
    public void delete(Long userId, Long noteId) {
        Note note = getOwned(userId, noteId);
        noteMapper.deleteById(note.getId());
    }

    /** 填充通用保存字段，并提取 Markdown 纯文本供检索使用 */
    private void applySaveFields(Note note, SaveRequest request) {
        note.setTitle(request.title().trim());
        String category = (request.category() == null || request.category().isBlank())
                ? "默认分类"
                : request.category().trim();
        note.setCategory(category);
        note.setContent(request.content());
        note.setPlainText(markdownService.stripToPlainText(request.content()));
        if (request.summary() != null) {
            note.setSummary(request.summary());
        }
        if (request.mastered() != null) {
            note.setMastered(request.mastered());
        }
    }
}
