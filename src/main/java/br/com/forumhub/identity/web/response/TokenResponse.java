package br.com.forumhub.identity.web.response;

public record TokenResponse(String accessToken, String refreshToken) {
}
