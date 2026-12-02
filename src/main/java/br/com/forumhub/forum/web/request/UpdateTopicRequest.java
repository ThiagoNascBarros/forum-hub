package br.com.forumhub.forum.web.request;

import br.com.forumhub.forum.application.command.UpdateTopicCommand;
import jakarta.validation.constraints.NotNull;

public record UpdateTopicRequest(
        @NotNull Long id,
        String title,
        String message,
        Long courseId
) {
    public UpdateTopicCommand toCommand() {
        return new UpdateTopicCommand(id, title, message, courseId);
    }
}
