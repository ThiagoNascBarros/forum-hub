package br.com.forumhub.identity.application.command;

public record RegisterUserCommand(String email, String password, String fullName, String nickname,
                                  String shortBiography, String biography) {
}
