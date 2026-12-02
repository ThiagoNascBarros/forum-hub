package br.com.forumhub.identity.web.request;

import br.com.forumhub.identity.application.command.LoginCommand;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(@NotBlank String email,
                        @NotBlank String password) {
    public LoginCommand toCommand() {
        return new LoginCommand(email, password);
    }
}
