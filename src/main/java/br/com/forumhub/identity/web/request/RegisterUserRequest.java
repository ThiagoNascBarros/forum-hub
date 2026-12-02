package br.com.forumhub.identity.web.request;

import br.com.forumhub.identity.application.command.RegisterUserCommand;
import jakarta.validation.constraints.NotBlank;

public record RegisterUserRequest(
        @NotBlank String email,
        @NotBlank String password,
        @NotBlank String fullName,
        @NotBlank String nickname,
        String shortBiography,
        String biography

) {
    public RegisterUserCommand toCommand() {
        return new RegisterUserCommand(email, password, fullName, nickname, shortBiography, biography);
    }
}
