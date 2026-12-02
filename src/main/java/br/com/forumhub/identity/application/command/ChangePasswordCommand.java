package br.com.forumhub.identity.application.command;

public record ChangePasswordCommand(String currentPassword, String newPassword, String newPasswordConfirmation) {
}
