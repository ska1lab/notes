-- 笔记复习助手 MySQL 8.0 初始化建表脚本
CREATE DATABASE IF NOT EXISTS notes_assistant
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE notes_assistant;

-- 1. 系统用户表（对接 Sa-Token 登录认证）
CREATE TABLE IF NOT EXISTS `sys_user` (
    `id`            bigint       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    `username`      varchar(50)  NOT NULL COMMENT '登录用户名',
    `password_hash` varchar(128) NOT NULL COMMENT '加盐SHA-256密码哈希',
    `nickname`      varchar(50)  NOT NULL COMMENT '用户昵称',
    `created_at`    datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`    datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sys_user_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统用户表';

-- 2. 复习笔记表（CRUD + Markdown纯文本 + 复习状态 + AI摘要回写）
CREATE TABLE IF NOT EXISTS `note` (
    `id`             bigint       NOT NULL AUTO_INCREMENT COMMENT '笔记ID',
    `user_id`        bigint       NOT NULL COMMENT '所属用户ID',
    `title`          varchar(120) NOT NULL COMMENT '笔记标题',
    `category`       varchar(50)  NOT NULL DEFAULT '默认分类' COMMENT '分类/课程名',
    `content`        longtext     NOT NULL COMMENT 'Markdown正文',
    `plain_text`     longtext     NOT NULL COMMENT '去格式纯文本（由MarkdownService提取）',
    `summary`        text         NULL     COMMENT 'AI总结生成的复习摘要',
    `mastered`       tinyint(1)   NOT NULL DEFAULT 0 COMMENT '是否已掌握（0-待复习，1-已掌握）',
    `review_count`   int          NOT NULL DEFAULT 0 COMMENT '复习打卡次数',
    `last_review_at` datetime     NULL     COMMENT '最近复习时间',
    `created_at`     datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`     datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_note_user_updated` (`user_id`, `updated_at` DESC),
    KEY `idx_note_user_category` (`user_id`, `category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='复习笔记表';
