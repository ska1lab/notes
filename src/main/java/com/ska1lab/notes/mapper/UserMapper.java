package com.ska1lab.notes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ska1lab.notes.entity.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户表 MyBatis-Plus Mapper，复用 BaseMapper 提供的基础 CRUD。
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
