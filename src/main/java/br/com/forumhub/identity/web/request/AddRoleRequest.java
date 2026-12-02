package br.com.forumhub.identity.web.request;

import br.com.forumhub.identity.application.command.AddRoleCommand;
import br.com.forumhub.identity.domain.RoleName;
import jakarta.validation.constraints.NotNull;

public record AddRoleRequest(@NotNull RoleName roleName) {
    public AddRoleCommand toCommand() {
        return new AddRoleCommand(roleName);
    }
}
