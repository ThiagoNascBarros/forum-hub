package br.com.forumhub.forum.web.response;

import br.com.forumhub.forum.domain.Topic;
import br.com.forumhub.forum.domain.TopicStatus;

import java.time.LocalDateTime;

public record TopicResponse(
        Long id,
        String title,
        String message,
        String author,
        TopicStatus status,
        LocalDateTime createdAt,
        Integer replyCount,
        String course
) {
    public TopicResponse(Topic topic) {
        this(topic.getId(), topic.getTitle(), topic.getMessage(), topic.getAuthor().getNickname(), topic.getStatus(), topic.getCreatedAt(), topic.getReplyCount(), topic.getCourse().getName());
    }
}
