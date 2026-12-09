package com.ska1lab.notes.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 轻量 Markdown 处理工具类（参考 Starlight 思路，零第三方解析依赖）。
 */
@Service
public class MarkdownService {

    public record OutlineItem(int level, String title, String anchor) {
    }

    /**
     * 提取笔记大纲标题（H1 - H6），方便前端或 AI 快速浏览章节结构。
     */
    public List<OutlineItem> buildOutline(String markdown) {
        List<OutlineItem> items = new ArrayList<>();
        if (markdown == null || markdown.isBlank()) {
            return items;
        }
        boolean inCodeBlock = false;
        for (String line : markdown.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("```")) {
                inCodeBlock = !inCodeBlock;
                continue;
            }
            if (inCodeBlock) {
                continue;
            }
            if (trimmed.matches("^#{1,6}\\s+.+")) {
                int level = 0;
                while (level < trimmed.length() && trimmed.charAt(level) == '#') {
                    level++;
                }
                String title = trimmed.substring(level).trim();
                items.add(new OutlineItem(level, title, slugify(title)));
            }
        }
        return items;
    }

    /**
     * 将 Markdown 剥离格式符号转为纯文本，供关键词检索与 AI 上下文精简使用。
     */
    public String stripToPlainText(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }
        StringBuilder plain = new StringBuilder();
        boolean inCodeBlock = false;
        for (String line : markdown.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("```")) {
                inCodeBlock = !inCodeBlock;
                continue;
            }
            if (inCodeBlock) {
                plain.append(trimmed).append('\n');
                continue;
            }
            String text = line
                    .replaceAll("^#{1,6}\\s+", "")
                    .replaceAll("^>\\s?", "")
                    .replaceAll("^[-*+]\\s+", "")
                    .replaceAll("^\\d+\\.\\s+", "")
                    .replaceAll("!\\[([^\\]]*)\\]\\([^)]*\\)", "$1")
                    .replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1")
                    .replaceAll("`([^`]+)`", "$1")
                    .replaceAll("(\\*\\*|__|~~)(.*?)\\1", "$2")
                    .replaceAll("(\\*|_)(.*?)\\1", "$2")
                    .trim();
            if (!text.isEmpty()) {
                plain.append(text).append('\n');
            }
        }
        return plain.toString().trim();
    }

    private String slugify(String title) {
        return title.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}\\s-]", "")
                .trim()
                .replaceAll("\\s+", "-");
    }
}
