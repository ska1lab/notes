package com.ska1lab.notes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 笔记模块入参模型（查询与返回直接复用贯穿三层的 Note 实体）。
 */
public final class NoteDto {

    private NoteDto() {
    }

    /** 创建或更新笔记的统一请求参数 */
    public record SaveRequest(
            @NotBlank(message = "笔记标题不能为空")
            @Size(max = 120, message = "标题不能超过 120 个字符")
            String title,
            @Size(max = 50, message = "分类不能超过 50 个字符")
            String category,
            @NotBlank(message = "笔记正文不能为空")
            String content,
            String summary,
            Boolean mastered
    ) {
    }
}
