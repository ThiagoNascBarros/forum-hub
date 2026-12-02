package br.com.forumhub.identity.application;

import br.com.forumhub.identity.domain.User;

public interface VerificationMailer {
    void sendVerificationEmail(User user);
}
