package br.com.forumhub.identity.application;

import br.com.forumhub.identity.application.command.AddRoleCommand;
import br.com.forumhub.identity.application.command.ChangePasswordCommand;
import br.com.forumhub.identity.application.command.RegisterUserCommand;
import br.com.forumhub.identity.application.command.UpdateProfileCommand;
import br.com.forumhub.identity.domain.contracts.PermissionPolicy;
import br.com.forumhub.identity.domain.RoleName;
import br.com.forumhub.identity.domain.contracts.repositories.RoleRepository;
import br.com.forumhub.identity.domain.User;
import br.com.forumhub.identity.domain.contracts.repositories.UserRepository;
import br.com.forumhub.shared.domain.BusinessRuleException;
import jakarta.transaction.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationMailer verificationMailer;
    private final RoleRepository roleRepository;
    private final PermissionPolicy permissionPolicy;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, VerificationMailer verificationMailer, RoleRepository roleRepository, PermissionPolicy permissionPolicy) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.verificationMailer = verificationMailer;
        this.roleRepository = roleRepository;
        this.permissionPolicy = permissionPolicy;
    }

    @Transactional
    public User register(RegisterUserCommand command) {
        var encodedPassword = passwordEncoder.encode(command.password());

        var role = roleRepository.findByName(RoleName.STUDENT);
        var user = new User(command.fullName(), command.email(), encodedPassword, command.nickname(),
                command.biography(), command.shortBiography(), role);

        verificationMailer.sendVerificationEmail(user);
        return userRepository.save(user);
    }

    @Transactional
    public void verifyAccount(String code) {
        var user = userRepository.findByVerificationToken(code).orElseThrow();
        user.verify();
    }

    public User findByNickname(String nickname) {
        return userRepository.findByNicknameIgnoreCaseAndVerifiedTrueAndActiveTrue(nickname).orElseThrow(
                () -> new BusinessRuleException("User not found!"));
    }

    @Transactional
    public User editProfile(User user, UpdateProfileCommand command) {
        return user.updateProfile(command.nickname(), command.shortBiography(), command.biography());
    }

    @Transactional
    public void changePassword(ChangePasswordCommand command, User loggedUser) {
        if(!passwordEncoder.matches(command.currentPassword(), loggedUser.getPassword())){
            throw new BusinessRuleException("Entered password does not match the current password!");
        }

        if(!command.newPassword().equals(command.newPasswordConfirmation())){
            throw new BusinessRuleException("Password and confirmation do not match!");
        }

        String encodedPassword = passwordEncoder.encode(command.newPassword());
        loggedUser.changePassword(encodedPassword);
    }

    @Transactional
    public void deactivateUser(Long id, User loggedUser) {
        var user = userRepository.findById(id).orElseThrow();

        if(!permissionPolicy.canActOn(loggedUser, user, "ROLE_ADMIN"))
            throw new AccessDeniedException("This operation is not allowed!");

        user.deactivate();
    }

    @Transactional
    public User addRole(Long id, AddRoleCommand command) {
        var user = userRepository.findById(id).orElseThrow();
        var role = roleRepository.findByName(command.roleName());
        user.addRole(role);
        return user;
    }

    @Transactional
    public void reactivateUser(Long id) {
        var user = userRepository.findById(id).orElseThrow();
        user.reactivate();
    }
}
