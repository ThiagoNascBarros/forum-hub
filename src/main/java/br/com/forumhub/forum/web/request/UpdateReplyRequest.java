package br.com.forumhub.forum.web.request;

import br.com.forumhub.forum.application.command.UpdateReplyCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdateReplyRequest(
        @NotNull Long id,
        @NotBlank String message
) {
    public UpdateReplyCommand toCommand() {
        return new UpdateReplyCommand(id, message);
    }
}
