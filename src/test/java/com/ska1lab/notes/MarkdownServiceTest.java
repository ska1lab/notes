package com.ska1lab.notes;

import com.ska1lab.notes.service.MarkdownService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MarkdownServiceTest {

    private final MarkdownService markdownService = new MarkdownService();

    @Test
    void shouldStripMarkdownToPlainTextAndBuildOutline() {
        String markdown = """
                # 复习总览

                这里是 **加粗** 和 `行内代码` 以及 [链接](https://example.com)。

                ## 核心考点
                - 第一条
                - 第二条

                ```java
                System.out.println("keep code content");
                ```
                """;

        String plain = markdownService.stripToPlainText(markdown);
        assertThat(plain).contains("复习总览")
                .contains("这里是 加粗 和 行内代码 以及 链接。")
                .contains("核心考点")
                .contains("第一条")
                .contains("System.out.println(\"keep code content\");")
                .doesNotContain("**")
                .doesNotContain("##");

        var outline = markdownService.buildOutline(markdown);
        assertThat(outline).hasSize(2);
        assertThat(outline.get(0).level()).isEqualTo(1);
        assertThat(outline.get(0).title()).isEqualTo("复习总览");
        assertThat(outline.get(1).level()).isEqualTo(2);
        assertThat(outline.get(1).title()).isEqualTo("核心考点");
    }
}
