package br.com.forumhub.api;

import br.com.forumhub.shared.domain.BusinessRuleException;
import br.com.forumhub.support.AbstractIntegrationTest;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;
import java.util.NoSuchElementException;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.startsWith;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Registration, account verification, login, token refresh and GitHub redirect (current behaviour). */
class AuthenticationApiTest extends AbstractIntegrationTest {

    private static final String EMAIL = "ana@example.com";

    // ---------- POST /register ----------

    @Test
    void register_returnsCreatedProfileWithoutPassword_andSendsVerificationEmail() throws Exception {
        String body = """
                {"email": "ana@example.com", "password": "secret-123", "fullName": "Ana Silva",
                 "nickname": "ana", "shortBiography": "dev", "biography": "long bio"}
                """;

        mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/ana")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.fullName").value("Ana Silva"))
                .andExpect(jsonPath("$.nickname").value("ana"))
                .andExpect(jsonPath("$.shortBiography").value("dev"))
                .andExpect(jsonPath("$.biography").value("long bio"))
                .andExpect(jsonPath("$.password").doesNotExist());

        // Not verified and not active until the e-mail link is used; role is STUDENT by default.
        assertThat(jdbc.queryForObject("SELECT verified FROM users WHERE email = ?", Boolean.class, EMAIL)).isFalse();
        assertThat(jdbc.queryForObject("SELECT active FROM users WHERE email = ?", Boolean.class, EMAIL)).isFalse();
        assertThat(jdbc.queryForObject("""
                SELECT p.name FROM users_roles up
                JOIN roles p ON p.id = up.role_id
                JOIN users u ON u.id = up.user_id
                WHERE u.email = ?""", String.class, EMAIL)).isEqualTo("STUDENT");

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, times(1)).send(sent.capture());
        MimeMessage mail = sent.getValue();
        assertThat(mail.getAllRecipients()[0].toString()).isEqualTo(EMAIL);
        assertThat((String) mail.getContent()).contains("/verify-account?code=" + verificationCodeOf(EMAIL));
    }

    @Test
    void register_missingRequiredFields_returns400WithFieldErrorList() throws Exception {
        String body = """
                {"password": "secret-123", "nickname": "ana"}
                """;

        mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[*].field", containsInAnyOrder("email", "fullName")))
                .andExpect(jsonPath("$[0].message").isNotEmpty());
    }

    @Test
    void register_malformedJson_returns400WithJacksonMessage() throws Exception {
        mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content("{\"email\":"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("JSON")));
    }

    @Test
    void register_duplicateEmail_returns500WithRawDatabaseMessage_andStillSendsEmail() throws Exception {
        registerUser(EMAIL, "ana");
        // Current behaviour: no conflict handling, the DB unique key surfaces as a generic 500.
        String duplicate = """
                {"email": "ana@example.com", "password": "x", "fullName": "Other", "nickname": "other"}
                """;
        mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(duplicate))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(startsWith("Error: ")));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, EMAIL)).isEqualTo(1);
        // Current behaviour: the e-mail is sent before the insert, so the second attempt still sends one.
        verify(mailSender, times(2)).send(any(MimeMessage.class));
    }

    @Test
    void register_shortBiographyLongerThan30Characters_returns500FromDatabaseColumnLimit() throws Exception {
        // Bean Validation has no size limit, but the column is VARCHAR(30) (migration V4).
        String body = """
                {"email": "ana@example.com", "password": "x", "fullName": "Ana", "nickname": "ana",
                 "shortBiography": "this bio is definitely longer than thirty characters"}
                """;
        mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(startsWith("Error: ")));
    }

    // ---------- GET /verify-account ----------

    @Test
    void verifyAccount_validCode_returnsOkAndActivatesUser() throws Exception {
        registerUser(EMAIL, "ana");

        mockMvc.perform(get("/verify-account").param("code", verificationCodeOf(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string("Account verified successfully!"));

        assertThat(jdbc.queryForObject("SELECT verified FROM users WHERE email = ?", Boolean.class, EMAIL)).isTrue();
        assertThat(jdbc.queryForObject("SELECT active FROM users WHERE email = ?", Boolean.class, EMAIL)).isTrue();
        assertThat(jdbc.queryForObject("SELECT verification_token FROM users WHERE email = ?", String.class, EMAIL)).isNull();
        assertThat(jdbc.queryForObject("SELECT verification_token_expires_at FROM users WHERE email = ?", LocalDateTime.class, EMAIL)).isNull();
    }

    @Test
    void verifyAccount_sameCodeUsedTwice_returns404() throws Exception {
        registerUser(EMAIL, "ana");
        String code = verificationCodeOf(EMAIL);
        verifyUser(EMAIL);

        mockMvc.perform(get("/verify-account").param("code", code))
                .andExpect(status().isNotFound());
    }

    @Test
    void verifyAccount_unknownCode_returns404WithEmptyBody() throws Exception {
        mockMvc.perform(get("/verify-account").param("code", "does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }

    @Test
    void verifyAccount_expiredCode_returns400WithMessage() throws Exception {
        registerUser(EMAIL, "ana");
        jdbc.update("UPDATE users SET verification_token_expires_at = ? WHERE email = ?", LocalDateTime.now().minusMinutes(1), EMAIL);

        mockMvc.perform(get("/verify-account").param("code", verificationCodeOf(EMAIL)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Verification link has expired!"));
        assertThat(jdbc.queryForObject("SELECT verified FROM users WHERE email = ?", Boolean.class, EMAIL)).isFalse();
    }

    @Test
    void verifyAccount_missingCodigoParameter_returns500() throws Exception {
        // Current behaviour: missing request parameter falls into the generic Exception handler.
        mockMvc.perform(get("/verify-account"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(startsWith("Error: ")));
    }

    // ---------- POST /login ----------

    @Test
    void login_verifiedUser_returnsAccessAndRefreshTokens() throws Exception {
        registerUser(EMAIL, "ana");
        verifyUser(EMAIL);

        login(EMAIL, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.refreshToken").isString());
    }

    @Test
    void login_wrongPassword_returns401() throws Exception {
        registerUser(EMAIL, "ana");
        verifyUser(EMAIL);

        login(EMAIL, "wrong-password").andExpect(status().isUnauthorized());
    }

    @Test
    void login_unverifiedUser_returns401() throws Exception {
        registerUser(EMAIL, "ana");

        login(EMAIL, PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void login_missingFields_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[*].field", containsInAnyOrder("email", "password")));
    }

    @Test
    void login_deactivatedUser_stillAuthenticates() throws Exception {
        // Current behaviour (bug): UserDetails.isEnabled() is not overridden, so the active flag is ignored at login.
        registerUser(EMAIL, "ana");
        verifyUser(EMAIL);
        jdbc.update("UPDATE users SET active = FALSE WHERE email = ?", EMAIL);

        login(EMAIL, PASSWORD).andExpect(status().isOk());
    }

    // ---------- POST /refresh-token ----------

    @Test
    void refreshToken_validRefreshToken_returnsNewTokenPair() throws Exception {
        registerUser(EMAIL, "ana");
        verifyUser(EMAIL);
        String refreshToken = readJson(login(EMAIL, PASSWORD).andReturn()).get("refreshToken").asText();

        mockMvc.perform(post("/refresh-token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"" + refreshToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.refreshToken").isString());
    }

    @Test
    void refreshToken_invalidToken_returns400WithMessage() throws Exception {
        mockMvc.perform(post("/refresh-token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"not-a-jwt\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Error verifying JWT access token!"));
    }

    @Test
    void refreshToken_accessTokenSentInstead_returns500() throws Exception {
        // Current behaviour: access and refresh tokens share issuer and key and have no type claim,
        // so the access token (subject = e-mail) fails later with NumberFormatException.
        registerUser(EMAIL, "ana");
        verifyUser(EMAIL);
        String accessToken = accessTokenOf(EMAIL, PASSWORD);

        mockMvc.perform(post("/refresh-token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"" + accessToken + "\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(startsWith("Error: ")));
    }

    @Test
    void refreshToken_forDeletedUser_returns404() throws Exception {
        registerUser(EMAIL, "ana");
        verifyUser(EMAIL);
        String refreshToken = readJson(login(EMAIL, PASSWORD).andReturn()).get("refreshToken").asText();
        jdbc.update("DELETE FROM users_roles WHERE user_id = ?", userIdOf(EMAIL));
        jdbc.update("DELETE FROM users WHERE email = ?", EMAIL);

        mockMvc.perform(post("/refresh-token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"" + refreshToken + "\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void refreshToken_missingField_returns400() throws Exception {
        mockMvc.perform(post("/refresh-token").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[0].field").value("refreshToken"));
    }

    // ---------- access check with a bearer token (FiltroTokenAcesso) ----------

    @Test
    void bearerToken_refreshTokenUsedForAccess_throwsFromFilter_currentBug() throws Exception {
        // Current behaviour (bug): the refresh token's subject is the user id, so the filter looks up
        // findByEmail("<id>") and throws NoSuchElementException outside the @RestControllerAdvice.
        // On a real server this becomes a 500; under MockMvc the exception is rethrown.
        registerUser(EMAIL, "ana");
        verifyUser(EMAIL);
        String refreshToken = readJson(login(EMAIL, PASSWORD).andReturn()).get("refreshToken").asText();

        assertThatThrownBy(() -> mockMvc.perform(get("/ana").header("Authorization", bearer(refreshToken))))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void bearerToken_invalidToken_throwsFromFilter_currentBug() throws Exception {
        // Filter exceptions bypass TratadorDeErros too: a garbage token is not turned into a clean 401.
        assertThatThrownBy(() -> mockMvc.perform(get("/ana").header("Authorization", bearer("garbage"))))
                .isInstanceOf(BusinessRuleException.class);
    }

    // ---------- GET /login/github ----------

    @Test
    void githubLogin_redirectsToGithubAuthorizeUrl() throws Exception {
        mockMvc.perform(get("/login/github"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", startsWith("https://github.com/login/oauth/authorize")))
                .andExpect(header().string("Location", containsString("client_id=test-client-id")))
                .andExpect(header().string("Location", containsString("redirect_uri=http://localhost:8080/login/github/authorization")));
    }
}
