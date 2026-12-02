package br.com.forumhub.identity.application;

import br.com.forumhub.identity.application.command.LoginCommand;
import br.com.forumhub.identity.domain.User;
import br.com.forumhub.identity.domain.contracts.repositories.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

@Service
public class AuthenticationService {

    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    private final UserRepository userRepository;

    public AuthenticationService(AuthenticationManager authenticationManager, TokenService tokenService, UserRepository userRepository) {
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
        this.userRepository = userRepository;
    }

    public AuthenticationTokens login(LoginCommand command) {
        var authenticationToken = new UsernamePasswordAuthenticationToken(command.email(), command.password());
        var authentication = authenticationManager.authenticate(authenticationToken);

        String accessToken = tokenService.generateAccessToken((User) authentication.getPrincipal());
        String refreshToken = tokenService.generateRefreshToken((User) authentication.getPrincipal());

        return new AuthenticationTokens(accessToken, refreshToken);
    }

    public AuthenticationTokens refresh(String refreshToken) {
        Long userId = Long.valueOf(tokenService.verifyToken(refreshToken));
        var user = userRepository.findById(userId).orElseThrow();

        String accessToken = tokenService.generateAccessToken(user);
        String newRefreshToken = tokenService.generateRefreshToken(user);

        return new AuthenticationTokens(accessToken, newRefreshToken);
    }
}
