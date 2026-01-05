package com.medical.backend.mapper;

import com.medical.backend.entity.Comment;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface CommentMapper {

    @Insert("INSERT INTO comments (target_id, user_id, user_name, parent_id, content, level) " +
            "VALUES (#{targetId}, #{userId}, #{userName}, #{parentId}, #{content}, #{level})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Comment comment);

    @Delete("DELETE FROM comments WHERE id = #{id}")
    int deleteById(Long id);

    @Update("UPDATE comments SET content = #{content} WHERE id = #{id}")
    int updateContent(@Param("id") Long id, @Param("content") String content);

    @Select("SELECT * FROM comments WHERE id = #{id}")
    Comment selectById(Long id);

    @Select("SELECT * FROM comments WHERE id = #{id} FOR UPDATE")
    Comment selectByIdForUpdate(Long id);

    /**
     * 查询指定目标下的所有评论（按时间正序，实际上树形组装由Service完成）
     */
    @Select("SELECT * FROM comments WHERE target_id = #{targetId} ORDER BY create_time ASC")
    List<Comment> findByTargetId(Long targetId);

    /**
     * 递归删除辅助：查询某评论的所有子节点
     * (简单实现只查一层，真实递归删除可能需要多次查询或数据库支持)
     * 这里为了简化，我们通常建议物理删除时只删除节点本身，或者标记删除。
     * 或者业务逻辑中先查出所有子孙ID再批量删。
     */
    @Select("SELECT * FROM comments WHERE parent_id = #{parentId}")
    List<Comment> findByParentId(Long parentId);
}
