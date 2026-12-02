package br.com.forumhub.identity.domain;

import br.com.forumhub.shared.domain.BusinessRuleException;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name="users")
public class User implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String fullName;
    private String email;
    private String password;
    private String nickname;
    private String biography;
    private String shortBiography;
    private Boolean verified;
    private String verificationToken;
    private LocalDateTime verificationTokenExpiresAt;
    private Boolean active;
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "users_roles",
                joinColumns = @JoinColumn(name = "user_id"),
                inverseJoinColumns = @JoinColumn(name = "role_id"))
    private List<Role> roles = new ArrayList<>();

    @Deprecated
    public User(){}

    public User(String fullName, String email, String encodedPassword, String nickname,
                String biography, String shortBiography, Role role) {
        this.fullName = fullName;
        this.email = email;
        this.password = encodedPassword;
        this.nickname = nickname;
        this.biography = biography;
        this.shortBiography = shortBiography;
        this.verified = false;
        this.verificationToken = UUID.randomUUID().toString();
        this.verificationTokenExpiresAt = LocalDateTime.now().plusMinutes(30);
        this.active = false;
        this.roles.add(role);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public String getNickname() {
        return nickname;
    }

    public String getBiography() {
        return biography;
    }

    public String getShortBiography() {
        return shortBiography;
    }

    public Long getId() {
        return id;
    }

    public String getVerificationToken() {
        return verificationToken;
    }

    public void verify() {
        if(verificationTokenExpiresAt.isBefore(LocalDateTime.now())){
            throw new BusinessRuleException("Verification link has expired!");
        }
        this.verified = true;
        this.active = true;
        this.verificationToken = null;
        this.verificationTokenExpiresAt = null;
    }

    public void deactivate() {
        this.active = false;
    }

    public User updateProfile(String nickname, String shortBiography, String biography) {
        if(nickname != null){
            this.nickname = nickname;
        }
        if(shortBiography != null){
            this.shortBiography = shortBiography;
        }
        if(biography != null){
            this.biography = biography;
        }
        return this;
    }

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    public void addRole(Role role) {
        this.roles.add(role);
    }

    public void reactivate() {
        this.active = true;
    }

}
