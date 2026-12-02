package br.com.forumhub.identity.infrastructure.security;

import br.com.forumhub.identity.domain.contracts.PermissionPolicy;
import br.com.forumhub.identity.domain.User;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RoleHierarchyPermissionPolicy implements PermissionPolicy {
    private final RoleHierarchy roleHierarchy;

    public RoleHierarchyPermissionPolicy(RoleHierarchy roleHierarchy) {
        this.roleHierarchy = roleHierarchy;
    }

    @Override
    public boolean canActOn(User loggedUser, User author, String desiredRole) {
        for(GrantedAuthority authority: loggedUser.getAuthorities()){
            var reachableAuthorities =  roleHierarchy.getReachableGrantedAuthorities(List.of(authority));

            for(GrantedAuthority role: reachableAuthorities){
                if(role.getAuthority().equals(desiredRole) || loggedUser.getId().equals(author.getId()))
                    return true;
            }
        }
        return false;
    }
}
