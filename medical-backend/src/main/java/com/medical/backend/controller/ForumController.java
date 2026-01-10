package com.medical.backend.controller;

import com.medical.backend.dto.CursorResponse;
import com.medical.backend.entity.ForumPost;
import com.medical.backend.service.ForumService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/forum")
public class ForumController {

    @Autowired
    private ForumService forumService;

    // Create a post (Student)
    @PostMapping("/create")
    public void createPost(@RequestBody Map<String, String> payload) {
        String title = payload.get("title");
        String content = payload.get("content");
        String author = payload.get("author");
        String requestId = payload.get("requestId");
        if (requestId == null || requestId.isEmpty()) {
            // Fallback if frontend forgot (or better: throw error)
            requestId = java.util.UUID.randomUUID().toString();
        }
        forumService.createPost(title, content, author, requestId);
    }

    // List all posts (Teacher mostly, or public feed)
    // cursor: id of last item from previous page, null for first page
    @GetMapping("/all")
    public CursorResponse<ForumPost> listAllPosts(
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "10") int size) {
        return forumService.getAllPosts(cursor, size);
    }

    // List my posts (Student)
    @GetMapping("/my")
    public CursorResponse<ForumPost> listMyPosts(@RequestParam String author,
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "10") int size) {
        return forumService.getMyPosts(author, cursor, size);
    }

    // Audit post (Teacher)
    @PutMapping("/{id}/audit")
    public void auditPost(@PathVariable Long id, @RequestBody Map<String, Object> payload) {
        String status = (String) payload.get("status");
        String comment = (String) payload.get("comment");
        Integer version = (Integer) payload.get("version"); // Frontend MUST pass this

        if (version == null) {
            throw new IllegalArgumentException("Version is required for optimistic locking");
        }

        forumService.auditPost(id, status, comment, version);
    }
}
