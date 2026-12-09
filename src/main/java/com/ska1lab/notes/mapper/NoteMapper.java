package com.ska1lab.notes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ska1lab.notes.entity.Note;
import org.apache.ibatis.annotations.Mapper;

/**
 * 笔记表 MyBatis-Plus Mapper，结合 LambdaQueryWrapper 完成检索与读写。
 */
@Mapper
public interface NoteMapper extends BaseMapper<Note> {
}
