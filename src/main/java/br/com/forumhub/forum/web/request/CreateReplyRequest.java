package br.com.forumhub.forum.web.request;

import br.com.forumhub.forum.application.command.CreateReplyCommand;
import jakarta.validation.constraints.NotBlank;

public record CreateReplyRequest(
        @NotBlank String message,
        @NotBlank String author) {
    public CreateReplyCommand toCommand() {
        return new CreateReplyCommand(message, author);
    }
}
