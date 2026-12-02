package br.com.forumhub.identity.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class GithubLoginService {

    private final String clientId;

    public GithubLoginService(@Value("${app.github.client-id}") String clientId) {
        this.clientId = clientId;
    }


    public String buildAuthorizationUrl() {
        return "https://github.com/login/oauth/authorize" +
            "?client_id=" + clientId +
            "&redirect_uri=http://localhost:8080/login/github/authorization" +
            "&scope=read:user,user:email";
    }

}
