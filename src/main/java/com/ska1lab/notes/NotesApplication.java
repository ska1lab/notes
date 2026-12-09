package com.ska1lab.notes;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 笔记复习助手后端启动类。
 * 扫描并注册 mapper 包下的 MyBatis-Plus Mapper 接口。
 */
@SpringBootApplication
@MapperScan("com.ska1lab.notes.mapper")
public class NotesApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotesApplication.class, args);
    }

}
