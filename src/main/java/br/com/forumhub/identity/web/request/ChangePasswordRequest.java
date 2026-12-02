package br.com.forumhub.identity.web.request;

import br.com.forumhub.identity.application.command.ChangePasswordCommand;
import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequest(@NotBlank String currentPassword,
                                    @NotBlank String newPassword,
                                    @NotBlank String newPasswordConfirmation) {
    public ChangePasswordCommand toCommand() {
        return new ChangePasswordCommand(currentPassword, newPassword, newPasswordConfirmation);
    }
}
