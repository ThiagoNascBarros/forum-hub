package br.com.forumhub.identity.domain.contracts;

import br.com.forumhub.identity.domain.User;

public interface PermissionPolicy {
    /**
     * True when the logged user may act on content written by {@code author}, given the role
     * required for the operation. This is the exact inverse of the old userLacksPermissions check.
     */
    boolean canActOn(User loggedUser, User author, String desiredRole);
}
