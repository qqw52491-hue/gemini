package com.medical.backend.service;

import com.medical.backend.dto.CursorResponse;
import com.medical.backend.entity.ForumPost;
import com.medical.backend.mapper.ForumPostMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ForumService {

    @Autowired
    private ForumPostMapper forumPostMapper;

    // requestId ensures idempotency
    public void createPost(String title, String content, String author, String requestId) {
        ForumPost post = new ForumPost();
        post.setTitle(title);
        post.setContent(content);
        post.setAuthor(author);
        post.setStatus("PENDING");
        post.setRequestId(requestId);

        try {
            forumPostMapper.insert(post);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // Idempotency: Ignore duplicate requests gracefully or throw specific error
            System.out.println("Duplicate request detected: " + requestId);
        }
    }

    public CursorResponse<ForumPost> getAllPosts(Long cursor, int size) {
        // Fetch one extra item to check if there are more
        List<ForumPost> list = forumPostMapper.selectAll(cursor, size + 1);
        return buildResponse(list, -1, size);
    }

    public CursorResponse<ForumPost> getMyPosts(String author, Long cursor, int size) {
        // Fetch one extra item to check if there are more
        List<ForumPost> list = forumPostMapper.selectByAuthor(author, cursor, size + 1);
        return buildResponse(list, -1, size);
    }

    private CursorResponse<ForumPost> buildResponse(List<ForumPost> list, long total, int size) {
        boolean hasMore = list.size() > size;
        if (hasMore) {
            // Remove the extra item, it was only for checking
            list.remove(list.size() - 1);
        }

        // Only provide nextCursor if there are actually more items to fetch
        Long nextCursor = null;
        if (hasMore && !list.isEmpty()) {
            nextCursor = list.get(list.size() - 1).getId();
        }
        return new CursorResponse<>(list, total, nextCursor, hasMore);
    }

    public void auditPost(Long id, String status, String comment, Integer version) {
        // Optimistic Locking: Directly update with expected version
        // No need to SELECT first, just try to update.
        int rows = forumPostMapper.updateStatusAndComment(id, status, comment, version);

        if (rows == 0) {
            // This means either:
            // 1. Post ID Not Found
            // 2. Version mismatch (Someone else updated it)
            throw new RuntimeException("Data has been modified by others (Optimistic Lock Failure), please refresh.");
        }
    }
}
