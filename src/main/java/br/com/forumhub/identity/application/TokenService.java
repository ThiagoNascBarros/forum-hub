package br.com.forumhub.identity.application;

import br.com.forumhub.identity.domain.User;

public interface TokenService {
    String generateAccessToken(User user);

    String generateRefreshToken(User user);

    String verifyToken(String token);
}
