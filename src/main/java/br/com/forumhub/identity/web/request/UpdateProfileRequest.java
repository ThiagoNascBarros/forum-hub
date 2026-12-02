package br.com.forumhub.identity.web.request;

import br.com.forumhub.identity.application.command.UpdateProfileCommand;

public record UpdateProfileRequest(String nickname,
                                   String shortBiography,
                                   String biography) {
    public UpdateProfileCommand toCommand() {
        return new UpdateProfileCommand(nickname, shortBiography, biography);
    }
}
