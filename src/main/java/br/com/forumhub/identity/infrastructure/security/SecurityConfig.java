package br.com.forumhub.identity.infrastructure.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final AccessTokenFilter accessTokenFilter;

    public SecurityConfig(AccessTokenFilter accessTokenFilter) {
        this.accessTokenFilter = accessTokenFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(
                        req -> {
                            req.requestMatchers("/login/**", "/refresh-token", "/register", "verify-account").permitAll();

                            req.requestMatchers(HttpMethod.GET, "/courses").permitAll();
                            req.requestMatchers(HttpMethod.GET, "/topics/**").permitAll();

                            req.requestMatchers(HttpMethod.POST, "/topics").hasRole("STUDENT");
                            req.requestMatchers(HttpMethod.PUT, "/topics").hasRole("STUDENT");
                            req.requestMatchers(HttpMethod.DELETE, "/topics/**").hasRole("STUDENT");

                            req.requestMatchers(HttpMethod.PATCH, "/topics/{topicId}/replies/**").hasAnyRole("INSTRUCTOR", "STUDENT");

                            req.requestMatchers(HttpMethod.PATCH, "/topics/**").hasRole("MODERATOR");

                            req.requestMatchers(HttpMethod.PATCH, "/add-role/**").hasRole("ADMIN");
                            req.requestMatchers(HttpMethod.PATCH, "/reactivate-account/**").hasRole("ADMIN");

                            req.anyRequest().authenticated();
                        }
                )
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .addFilterBefore(accessTokenFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public RoleHierarchy roleHierarchy(){
        String hierarchy = "ROLE_ADMIN > ROLE_MODERATOR\n"+
                "ROLE_MODERATOR > ROLE_INSTRUCTOR\n"+
                "ROLE_MODERATOR > ROLE_STUDENT";
        return RoleHierarchyImpl.fromHierarchy(hierarchy);
    }
}
