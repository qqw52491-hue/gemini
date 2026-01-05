package com.medical.backend.service;

import com.medical.backend.entity.Comment;
import com.medical.backend.mapper.CommentMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CommentService {

    @Autowired
    private CommentMapper commentMapper;

    /**
     * 发表评论
     */
    @Transactional
    public Comment addComment(Comment comment) {
        // 如果有 parentId，计算 level
        if (comment.getParentId() != null && comment.getParentId() > 0) {
            // 使用 selectByIdForUpdate 锁定父评论行，防止在插入子评论时父评论被删除
            Comment parent = commentMapper.selectByIdForUpdate(comment.getParentId());
            if (parent == null) {
                throw new RuntimeException("父评论不存在");
            }
            comment.setLevel(parent.getLevel() + 1);
        } else {
            comment.setParentId(0L);
            comment.setLevel(1);
        }

        commentMapper.insert(comment);
        return comment;
    }

    /**
     * 删除评论 (递归删除)
     * 如果删除父评论，其下的所有子评论（回复）也会被一并删除。
     */
    @Transactional
    public boolean deleteComment(Long id) {
        // 0. 先锁定当前评论，防止并发删除或修改
        // 如果当前ID不存在，直接返回false
        Comment current = commentMapper.selectByIdForUpdate(id);
        if (current == null) {
            return false;
        }

        // 1. 递归查找并删除所有子评论
        // 此时我们已经持有了当前行的锁，其他事务无法删除当前行，
        // 但为了安全，我们在递归删除子评论时，也会在子方法里锁住子评论。
        List<Comment> children = commentMapper.findByParentId(id);
        for (Comment child : children) {
            deleteComment(child.getId()); // 递归调用
        }

        // 2. 删除当前评论
        return commentMapper.deleteById(id) > 0;
    }

    /**
     * 修改评论
     */
    public boolean updateComment(Long id, String content) {
        return commentMapper.updateContent(id, content) > 0;
    }

    /**
     * 获取评论树
     */
    public List<Comment> getCommentTree(Long targetId) {
        // 1. 查出该目标下所有评论
        List<Comment> allComments = commentMapper.findByTargetId(targetId);

        // 2. 组装成树形结构
        return buildTree(allComments);
    }

    /**
     * 将扁平集合转为树形集合
     */
    private List<Comment> buildTree(List<Comment> comments) {
        List<Comment> roots = new ArrayList<>();
        Map<Long, Comment> map = new HashMap<>();

        // 1. 建立 ID -> Node 映射
        for (Comment c : comments) {
            c.setChildren(new ArrayList<>()); // 确保初始化
            map.put(c.getId(), c);
        }

        // 2. 组装关系
        for (Comment c : comments) {
            Long parentId = c.getParentId();
            if (parentId == null || parentId == 0) {
                roots.add(c);
            } else {
                Comment parent = map.get(parentId);
                if (parent != null) {
                    parent.getChildren().add(c);
                } else {
                    // 如果父节点没找到（可能被删了），可以作为顶级处理，或者忽略
                    // 这里选择作为顶级
                    roots.add(c);
                }
            }
        }
        return roots;
    }
}
