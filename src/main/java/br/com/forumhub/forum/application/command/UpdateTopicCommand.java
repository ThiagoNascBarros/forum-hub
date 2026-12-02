package br.com.forumhub.forum.application.command;

public record UpdateTopicCommand(Long id, String title, String message, Long courseId) {
}
