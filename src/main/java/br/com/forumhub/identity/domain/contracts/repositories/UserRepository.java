package br.com.forumhub.identity.domain.contracts.repositories;

import br.com.forumhub.identity.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCaseAndVerifiedTrue(String email);

    Optional<User> findByVerificationToken(String code);

    Optional<User> findByNicknameIgnoreCaseAndVerifiedTrueAndActiveTrue(String nickname);
}
