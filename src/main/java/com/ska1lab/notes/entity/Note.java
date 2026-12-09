package com.ska1lab.notes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 笔记核心数据模型，贯穿 Mapper -> Service -> Controller 三层。
 */
@TableName("note")
public class Note {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属用户 ID（用于多用户数据隔离） */
    private Long userId;

    /** 笔记标题 */
    private String title;

    /** 课程或主题分类 */
    private String category;

    /** Markdown 原始正文 */
    private String content;

    /** 去格式纯文本（由 MarkdownService 自动提取，供模糊检索使用） */
    private String plainText;

    /** AI 总结并持久化保存的复习摘要 */
    private String summary;

    /** 掌握状态：false 待复习，true 已掌握 */
    private Boolean mastered;

    /** 累计复习打卡次数 */
    private Integer reviewCount;

    /** 最近一次复习打卡时间 */
    private LocalDateTime lastReviewAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getPlainText() {
        return plainText;
    }

    public void setPlainText(String plainText) {
        this.plainText = plainText;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public Boolean getMastered() {
        return mastered;
    }

    public void setMastered(Boolean mastered) {
        this.mastered = mastered;
    }

    public Integer getReviewCount() {
        return reviewCount;
    }

    public void setReviewCount(Integer reviewCount) {
        this.reviewCount = reviewCount;
    }

    public LocalDateTime getLastReviewAt() {
        return lastReviewAt;
    }

    public void setLastReviewAt(LocalDateTime lastReviewAt) {
        this.lastReviewAt = lastReviewAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
