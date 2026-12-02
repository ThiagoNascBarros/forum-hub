package br.com.forumhub.forum.application.command;

public record CreateTopicCommand(String title, String message, Long courseId) {
}
