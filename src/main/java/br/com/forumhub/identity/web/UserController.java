package br.com.forumhub.identity.web;

import br.com.forumhub.identity.application.UserService;
import br.com.forumhub.identity.domain.User;
import br.com.forumhub.identity.web.request.AddRoleRequest;
import br.com.forumhub.identity.web.request.ChangePasswordRequest;
import br.com.forumhub.identity.web.request.RegisterUserRequest;
import br.com.forumhub.identity.web.request.UpdateProfileRequest;
import br.com.forumhub.identity.web.response.UserResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@RequestBody @Valid RegisterUserRequest request, UriComponentsBuilder uriBuilder){
        var user = userService.register(request.toCommand());
        var uri = uriBuilder.path("/{nickname}").buildAndExpand(user.getNickname()).toUri();
        return ResponseEntity.created(uri).body(new UserResponse(user));
    }

    @GetMapping("/verify-account")
    public ResponseEntity<String> verifyAccount(@RequestParam String code){
        userService.verifyAccount(code);
        return ResponseEntity.ok("Account verified successfully!");
    }

    @GetMapping("/{nickname}")
    public ResponseEntity<UserResponse> showProfile(@PathVariable String nickname){
        var user = userService.findByNickname(nickname);
        return ResponseEntity.ok(new UserResponse(user));
    }

    @PutMapping("/profile")
    public ResponseEntity<UserResponse> editProfile(@RequestBody @Valid UpdateProfileRequest request, @AuthenticationPrincipal User loggedUser){
        var user = userService.editProfile(loggedUser, request.toCommand());
        return ResponseEntity.ok(new UserResponse(user));
    }

    @PatchMapping("/change-password")
    public ResponseEntity<Void> changePassword(@RequestBody @Valid ChangePasswordRequest request, @AuthenticationPrincipal User loggedUser){
        userService.changePassword(request.toCommand(), loggedUser);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/deactivate")
    public ResponseEntity<Void> deactivateUser(@PathVariable Long id, @AuthenticationPrincipal User loggedUser){
        userService.deactivateUser(id, loggedUser);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/reactivate-account/{id}")
    public ResponseEntity<Void> reactivateUser(@PathVariable Long id){
        userService.reactivateUser(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/add-role/{id}")
    public ResponseEntity<UserResponse> addRole(@PathVariable Long id, @RequestBody @Valid AddRoleRequest request){
        var user = userService.addRole(id, request.toCommand());
        return ResponseEntity.ok(new UserResponse(user));
    }
}
