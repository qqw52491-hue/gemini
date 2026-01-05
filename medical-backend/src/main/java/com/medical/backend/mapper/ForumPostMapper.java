package com.medical.backend.mapper;

import com.medical.backend.entity.ForumPost;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ForumPostMapper {
    int insert(ForumPost post);

    // Cursor-based pagination: cursor is the last id from previous page, null for
    // first page
    List<ForumPost> selectAll(@Param("cursor") Long cursor, @Param("limit") int limit);

    List<ForumPost> selectByAuthor(@Param("author") String author, @Param("cursor") Long cursor,
            @Param("limit") int limit);

    ForumPost selectById(Long id);

    int updateStatusAndComment(@Param("id") Long id, @Param("status") String status, @Param("comment") String comment,
            @Param("ver") Integer version);

    // Logical delete
    @org.apache.ibatis.annotations.Update("UPDATE forum_post SET is_deleted = 1 WHERE id = #{id}")
    int delete(Long id);
}
