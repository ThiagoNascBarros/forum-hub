package br.com.forumhub.forum.web.response;

import br.com.forumhub.forum.domain.Reply;

import java.time.LocalDateTime;

public record ReplyResponse(
        Long id,
        String message,
        String author,
        LocalDateTime createdAt,
        Boolean solution
) {
    public ReplyResponse(Reply reply) {
        this(reply.getId(), reply.getMessage(), reply.getAuthor(), reply.getCreatedAt(), reply.isSolution());
    }
}
