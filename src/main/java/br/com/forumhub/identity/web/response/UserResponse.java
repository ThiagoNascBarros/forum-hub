package br.com.forumhub.identity.web.response;

import br.com.forumhub.identity.domain.User;

public record UserResponse(Long id,
                           String email,
                           String fullName,
                           String nickname,
                           String shortBiography,
                           String biography
) {
    public UserResponse(User user) {
        this(user.getId(), user.getUsername(),
                user.getFullName(), user.getNickname(),
                user.getShortBiography(), user.getBiography());
    }
}
