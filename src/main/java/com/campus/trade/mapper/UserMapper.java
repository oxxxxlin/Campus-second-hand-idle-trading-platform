package com.campus.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.trade.entity.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户 Mapper：单表 CRUD 由 MyBatis-Plus 自动提供
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
