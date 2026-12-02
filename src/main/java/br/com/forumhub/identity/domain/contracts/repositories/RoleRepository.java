package br.com.forumhub.identity.domain.contracts.repositories;

import br.com.forumhub.identity.domain.Role;
import br.com.forumhub.identity.domain.RoleName;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Long> {
    Role findByName(RoleName roleName);
}
