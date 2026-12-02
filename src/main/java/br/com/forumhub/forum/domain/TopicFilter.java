package br.com.forumhub.forum.domain;

public record TopicFilter(String category, Long courseId, Boolean unanswered, Boolean solved) {
}
