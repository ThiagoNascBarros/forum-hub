package br.com.forumhub.identity.infrastructure.security;

import br.com.forumhub.identity.domain.Role;
import br.com.forumhub.identity.domain.RoleName;
import br.com.forumhub.identity.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class RoleHierarchyPermissionPolicyTest {

    // Same hierarchy as SecurityConfig#roleHierarchy.
    private final RoleHierarchyPermissionPolicy policy = new RoleHierarchyPermissionPolicy(
            RoleHierarchyImpl.fromHierarchy("ROLE_ADMIN > ROLE_MODERATOR\n" +
                    "ROLE_MODERATOR > ROLE_INSTRUCTOR\n" +
                    "ROLE_MODERATOR > ROLE_STUDENT"));

    private static User user(long id, RoleName... roles) {
        var user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        for (RoleName roleName : roles) {
            var role = new Role();
            ReflectionTestUtils.setField(role, "name", roleName);
            user.addRole(role);
        }
        return user;
    }

    @Test
    void studentCannotActOnSomeoneElsesContentRequiringModerator() {
        assertThat(policy.canActOn(user(1, RoleName.STUDENT), user(2), "ROLE_MODERATOR")).isFalse();
    }

    @Test
    void moderatorCanActOnAnyContentRequiringModerator() {
        assertThat(policy.canActOn(user(1, RoleName.MODERATOR), user(2), "ROLE_MODERATOR")).isTrue();
    }

    @Test
    void adminReachesModeratorThroughHierarchy() {
        assertThat(policy.canActOn(user(1, RoleName.ADMIN), user(2), "ROLE_MODERATOR")).isTrue();
    }

    @Test
    void moderatorReachesInstructorThroughHierarchy() {
        assertThat(policy.canActOn(user(1, RoleName.MODERATOR), user(2), "ROLE_INSTRUCTOR")).isTrue();
    }

    @Test
    void authorCanActOnOwnContentEvenWithoutTheRole() {
        assertThat(policy.canActOn(user(1, RoleName.STUDENT), user(1), "ROLE_MODERATOR")).isTrue();
    }

    @Test
    void userWithNoAuthoritiesCannotActEvenOnOwnContent() {
        assertThat(policy.canActOn(user(1), user(1), "ROLE_MODERATOR")).isFalse();
    }
}
