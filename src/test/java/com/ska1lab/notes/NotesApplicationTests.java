package com.ska1lab.notes;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ska1lab.notes.entity.Note;
import com.ska1lab.notes.entity.User;
import com.ska1lab.notes.mapper.NoteMapper;
import com.ska1lab.notes.mapper.UserMapper;
import com.ska1lab.notes.service.NoteService;
import com.ska1lab.notes.service.NoteTools;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class NotesApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private NoteMapper noteMapper;

    @Autowired
    private NoteService noteService;

    @Test
    void contextLoadsAndAuthNoteCrudAndToolsWork() throws Exception {
        // 1. 未登录访问受保护接口返回 401；缺失静态资源返回 404 且图标可正常访问
        mockMvc.perform(get("/api/notes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
        mockMvc.perform(get("/favicon.ico"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
        mockMvc.perform(get("/favicon.svg"))
                .andExpect(status().isOk());

        String uniqueUsername = "test_user_" + System.currentTimeMillis();
        Long createdUserId = null;

        try {
            // 2. 注册新用户并获取 Sa-Token
            MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "username": "%s",
                                      "password": "password123",
                                      "nickname": "测试同学"
                                    }
                                    """.formatted(uniqueUsername)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.username").value(uniqueUsername))
                    .andExpect(jsonPath("$.data.tokenValue").isNotEmpty())
                    .andReturn();

            JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
            createdUserId = regJson.path("data").path("id").asLong();
            String token = regJson.path("data").path("tokenValue").asString();

            // 3. 携带 Sa-Token 创建笔记
            MvcResult createResult = mockMvc.perform(post("/api/notes")
                            .header("satoken", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Spring Boot 4 测试笔记",
                                      "category": "测试分类",
                                      "content": "## 核心概念\\n这里是 **重要知识点**。"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.title").value("Spring Boot 4 测试笔记"))
                    .andExpect(jsonPath("$.data.plainText").value("核心概念\n这里是 重要知识点。"))
                    .andReturn();

            long noteId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                    .path("data").path("id").asLong();

            // 4. 查询列表、更新笔记、复习打卡
            mockMvc.perform(get("/api/notes")
                            .header("satoken", token)
                            .param("keyword", "重要知识点"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].id").value(noteId));

            mockMvc.perform(put("/api/notes/" + noteId)
                            .header("satoken", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Spring Boot 4 测试笔记（已修订）",
                                      "category": "Spring Boot",
                                      "content": "## 修订后\\n补充内容"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.title").value("Spring Boot 4 测试笔记（已修订）"));

            mockMvc.perform(patch("/api/notes/" + noteId + "/review")
                            .header("satoken", token)
                            .param("mastered", "true"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.mastered").value(true))
                    .andExpect(jsonPath("$.data.reviewCount").value(1));

            // 4.1 校验笔记大纲提取接口
            mockMvc.perform(get("/api/notes/" + noteId + "/outline")
                            .header("satoken", token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].level").value(2))
                    .andExpect(jsonPath("$.data[0].title").value("修订后"));

            // 5. 验证 NoteTools Function Calling 工具方法
            List<String> toolEvents = new ArrayList<>();
            NoteTools tools = new NoteTools(noteService, createdUserId, evt -> toolEvents.add(evt.toolName()));
            tools.saveNoteSummary(noteId, "AI 工具保存的测试摘要");
            var detail = tools.getNoteDetail(noteId);
            assertThat(detail.get("summary")).isEqualTo("AI 工具保存的测试摘要");
            assertThat(toolEvents).containsExactly("saveNoteSummary", "getNoteDetail");

            // 6. 删除笔记并退出登录
            mockMvc.perform(delete("/api/notes/" + noteId)
                            .header("satoken", token))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/auth/logout")
                            .header("satoken", token))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/auth/me")
                            .header("satoken", token))
                    .andExpect(status().isUnauthorized());
        } finally {
            if (createdUserId != null) {
                noteMapper.delete(new LambdaQueryWrapper<Note>().eq(Note::getUserId, createdUserId));
                userMapper.delete(new LambdaQueryWrapper<User>().eq(User::getId, createdUserId));
            }
        }
    }
}
