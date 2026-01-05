package com.medical.backend.mapper;

import com.medical.backend.entity.User;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface UserMapper {
    User findByUsername(@org.apache.ibatis.annotations.Param("username") String username);

    int insert(User user);

    List<User> selectAll();

    int deleteById(Long id);
}
