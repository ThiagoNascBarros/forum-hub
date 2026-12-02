package br.com.forumhub.forum.web.request;

import br.com.forumhub.forum.application.command.CreateTopicCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateTopicRequest(
         @NotBlank String title,
         @NotBlank String message,
         @NotNull Long courseId
) {
    public CreateTopicCommand toCommand() {
        return new CreateTopicCommand(title, message, courseId);
    }
}
