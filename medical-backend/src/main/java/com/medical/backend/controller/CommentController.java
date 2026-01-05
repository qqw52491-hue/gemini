package com.medical.backend.controller;

import com.medical.backend.entity.Comment;
import com.medical.backend.service.CommentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/comments")
public class CommentController {

    @Autowired
    private CommentService commentService;

    /**
     * 获取某目标下的评论树
     */
    @GetMapping("/tree")
    public Mono<List<Comment>> getTree(@RequestParam Long targetId) {
        // 使用 Mono.fromCallable 包装阻塞调用
        return Mono.fromCallable(() -> commentService.getCommentTree(targetId));
    }

    /**
     * 发表评论
     */
    @PostMapping("/add")
    public Mono<Comment> addComment(@RequestBody Comment comment) {
        return Mono.fromCallable(() -> commentService.addComment(comment));
    }

    /**
     * 删除评论
     */
    @DeleteMapping("/{id}")
    public Mono<Map<String, Object>> deleteComment(@PathVariable Long id) {
        return Mono.fromCallable(() -> {
            boolean success = commentService.deleteComment(id);
            return Map.of("success", success, "id", id);
        });
    }

    /**
     * 修改评论
     */
    @PutMapping("/{id}")
    public Mono<Map<String, Object>> updateComment(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return Mono.fromCallable(() -> {
            boolean success = commentService.updateComment(id, body.get("content"));
            return Map.of("success", success, "id", id);
        });
    }
}
