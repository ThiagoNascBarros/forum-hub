package br.com.forumhub.api;

import br.com.forumhub.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.startsWith;

/** User profile, password, account (de)activation and role management (current behaviour). */
class UserApiTest extends AbstractIntegrationTest {

    private static final String ANA = "ana@example.com";
    private static final String BOB = "bob@example.com";

    // ---------- GET /{nickname} ----------

    @Test
    void profile_authenticatedUser_getsPublicProfileOfVerifiedActiveUser() throws Exception {
        String token = createUserAndLogin(ANA, "ana");
        createUserAndLogin(BOB, "bob");

        mockMvc.perform(get("/bob").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value(BOB))
                .andExpect(jsonPath("$.fullName").value("Full Name bob"))
                .andExpect(jsonPath("$.nickname").value("bob"))
                .andExpect(jsonPath("$.shortBiography").value("short bio"))
                .andExpect(jsonPath("$.biography").value("long bio"));
    }

    @Test
    void profile_nicknameLookupIsCaseInsensitive() throws Exception {
        String token = createUserAndLogin(ANA, "ana");

        mockMvc.perform(get("/ANA").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("ana"));
    }

    @Test
    void profile_anonymousRequest_returns403() throws Exception {
        // Current behaviour: the profile route is not in permitAll, so anonymous callers get a bare 403.
        createUserAndLogin(ANA, "ana");

        mockMvc.perform(get("/ana")).andExpect(status().isForbidden());
    }

    @Test
    void profile_unknownNickname_returns400WithMessage() throws Exception {
        String token = createUserAndLogin(ANA, "ana");

        mockMvc.perform(get("/nobody").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("User not found!"));
    }

    @Test
    void profile_deactivatedUser_isNotFound() throws Exception {
        String token = createUserAndLogin(ANA, "ana");
        createUserAndLogin(BOB, "bob");
        jdbc.update("UPDATE users SET active = FALSE WHERE email = ?", BOB);

        mockMvc.perform(get("/bob").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("User not found!"));
    }

    // ---------- PUT /profile ----------

    @Test
    void editProfile_returnsUpdatedFieldsAndKeepsOmittedOnes() throws Exception {
        String token = createUserAndLogin(ANA, "ana");

        mockMvc.perform(put("/profile").header("Authorization", bearer(token)).contentType(APPLICATION_JSON)
                        .content("""
                                {"nickname": "ana2", "shortBiography": "new bio"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("ana2"))
                .andExpect(jsonPath("$.shortBiography").value("new bio"))
                .andExpect(jsonPath("$.biography").value("long bio"))
                .andExpect(jsonPath("$.fullName").value("Full Name ana"));
    }

    @Test
    void editProfile_changesAreNotPersisted_currentBug() throws Exception {
        // Current behaviour (bug): the user comes from the security filter outside a transaction,
        // so the change is made to a detached entity and never written. The response still shows it.
        String token = createUserAndLogin(ANA, "ana");

        mockMvc.perform(put("/profile").header("Authorization", bearer(token)).contentType(APPLICATION_JSON)
                        .content("""
                                {"shortBiography": "new bio"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortBiography").value("new bio"));

        assertThat(jdbc.queryForObject("SELECT short_biography FROM users WHERE email = ?", String.class, ANA))
                .isEqualTo("short bio");
    }

    @Test
    void editProfile_nicknameTakenByAnotherUser_isAcceptedButNotPersisted_currentBug() throws Exception {
        // Current behaviour (bug): no duplicate check. The change is never flushed (detached entity, see above),
        // so the unique nickname constraint is never hit and the response reports the taken nickname.
        String token = createUserAndLogin(ANA, "ana");
        createUserAndLogin(BOB, "bob");

        mockMvc.perform(put("/profile").header("Authorization", bearer(token)).contentType(APPLICATION_JSON)
                        .content("""
                                {"nickname": "bob"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("bob"));

        assertThat(jdbc.queryForObject("SELECT nickname FROM users WHERE email = ?", String.class, ANA)).isEqualTo("ana");
    }

    @Test
    void editProfile_anonymousRequest_returns403() throws Exception {
        mockMvc.perform(put("/profile").contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    // ---------- PATCH /change-password ----------

    @Test
    void changePassword_wrongCurrentPassword_returns400WithMessage() throws Exception {
        String token = createUserAndLogin(ANA, "ana");

        mockMvc.perform(patch("/change-password").header("Authorization", bearer(token)).contentType(APPLICATION_JSON)
                        .content("""
                                {"currentPassword": "wrong", "newPassword": "new-pass", "newPasswordConfirmation": "new-pass"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Entered password does not match the current password!"));
    }

    @Test
    void changePassword_confirmationDoesNotMatch_returns400WithMessage() throws Exception {
        String token = createUserAndLogin(ANA, "ana");

        mockMvc.perform(patch("/change-password").header("Authorization", bearer(token)).contentType(APPLICATION_JSON)
                        .content("""
                                {"currentPassword": "%s", "newPassword": "new-pass", "newPasswordConfirmation": "other"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Password and confirmation do not match!"));
    }

    @Test
    void changePassword_valid_returns204_butNewPasswordIsNotPersisted_currentBug() throws Exception {
        // Same detached-entity problem as editProfile: the call succeeds but the old password keeps working.
        String token = createUserAndLogin(ANA, "ana");

        mockMvc.perform(patch("/change-password").header("Authorization", bearer(token)).contentType(APPLICATION_JSON)
                        .content("""
                                {"currentPassword": "%s", "newPassword": "new-pass", "newPasswordConfirmation": "new-pass"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isNoContent());

        login(ANA, PASSWORD).andExpect(status().isOk());
        login(ANA, "new-pass").andExpect(status().isUnauthorized());
    }

    @Test
    void changePassword_missingField_returns400() throws Exception {
        String token = createUserAndLogin(ANA, "ana");

        mockMvc.perform(patch("/change-password").header("Authorization", bearer(token)).contentType(APPLICATION_JSON)
                        .content("""
                                {"currentPassword": "%s"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[*].field", containsInAnyOrder("newPassword", "newPasswordConfirmation")));
    }

    // ---------- DELETE /deactivate ----------

    @Test
    void deactivate_anyAuthenticatedUser_reachesControllerAndReturns500() throws Exception {
        // Current behaviour (bug): the handler declares @PathVariable id but the route has no {id},
        // so argument binding fails with a 500. Only the security layer decides who can call it.
        String token = createUserAndLogin(ANA, "ana");

        mockMvc.perform(delete("/deactivate").header("Authorization", bearer(token)))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(startsWith("Error: ")));
    }

    @Test
    void deactivate_anonymousRequest_returns403() throws Exception {
        mockMvc.perform(delete("/deactivate")).andExpect(status().isForbidden());
    }

    // ---------- PATCH /reactivate-account/{id} (ADMIN only) ----------

    @Test
    void reactivate_admin_setsUserActiveAgain_returns204() throws Exception {
        String adminToken = createUserAndLogin("admin@example.com", "admin", "ADMIN");
        createUserAndLogin(BOB, "bob");
        jdbc.update("UPDATE users SET active = FALSE WHERE email = ?", BOB);

        mockMvc.perform(patch("/reactivate-account/{id}", userIdOf(BOB)).header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT active FROM users WHERE email = ?", Boolean.class, BOB)).isTrue();
    }

    @Test
    void reactivate_moderatorIsForbidden() throws Exception {
        String moderatorToken = createUserAndLogin("mod@example.com", "mod", "MODERATOR");
        createUserAndLogin(BOB, "bob");

        mockMvc.perform(patch("/reactivate-account/{id}", userIdOf(BOB)).header("Authorization", bearer(moderatorToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void reactivate_studentIsForbidden() throws Exception {
        String studentToken = createUserAndLogin(ANA, "ana");
        createUserAndLogin(BOB, "bob");

        mockMvc.perform(patch("/reactivate-account/{id}", userIdOf(BOB)).header("Authorization", bearer(studentToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void reactivate_unknownUser_returns404() throws Exception {
        String adminToken = createUserAndLogin("admin@example.com", "admin", "ADMIN");

        mockMvc.perform(patch("/reactivate-account/{id}", 999_999L).header("Authorization", bearer(adminToken)))
                .andExpect(status().isNotFound());
    }

    // ---------- PATCH /add-role/{id} (ADMIN only) ----------

    @Test
    void addRole_admin_grantsRoleAndReturnsProfile() throws Exception {
        String adminToken = createUserAndLogin("admin@example.com", "admin", "ADMIN");
        createUserAndLogin(BOB, "bob");

        mockMvc.perform(patch("/add-role/{id}", userIdOf(BOB))
                        .header("Authorization", bearer(adminToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"roleName": "INSTRUCTOR"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("bob"));

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM users_roles up JOIN roles p ON p.id = up.role_id
                WHERE up.user_id = ? AND p.name = 'INSTRUCTOR'""", Integer.class, userIdOf(BOB))).isEqualTo(1);
    }

    @Test
    void addRole_roleAlreadyHeld_returns500() throws Exception {
        // Current behaviour: duplicate row in users_roles violates the composite primary key.
        String adminToken = createUserAndLogin("admin@example.com", "admin", "ADMIN");
        createUserAndLogin(BOB, "bob");

        mockMvc.perform(patch("/add-role/{id}", userIdOf(BOB))
                        .header("Authorization", bearer(adminToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"roleName": "STUDENT"}
                                """))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(startsWith("Error: ")));
    }

    @Test
    void addRole_unknownRoleName_returns400() throws Exception {
        String adminToken = createUserAndLogin("admin@example.com", "admin", "ADMIN");
        createUserAndLogin(BOB, "bob");

        mockMvc.perform(patch("/add-role/{id}", userIdOf(BOB))
                        .header("Authorization", bearer(adminToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"roleName": "GOD"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addRole_nonAdmin_returns403() throws Exception {
        String moderatorToken = createUserAndLogin("mod@example.com", "mod", "MODERATOR");
        createUserAndLogin(BOB, "bob");

        mockMvc.perform(patch("/add-role/{id}", userIdOf(BOB))
                        .header("Authorization", bearer(moderatorToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"roleName": "INSTRUCTOR"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void addRole_unknownUser_returns404() throws Exception {
        String adminToken = createUserAndLogin("admin@example.com", "admin", "ADMIN");

        mockMvc.perform(patch("/add-role/{id}", 999_999L)
                        .header("Authorization", bearer(adminToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"roleName": "INSTRUCTOR"}
                                """))
                .andExpect(status().isNotFound());
    }
}
