package br.com.forumhub.identity.application.command;

public record UpdateProfileCommand(String nickname, String shortBiography, String biography) {
}
