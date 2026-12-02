package br.com.forumhub.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.MySQLContainer;

import java.util.Properties;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base class for every Spring test. The datasource is always the Testcontainers MySQL
 * instance (via @ServiceConnection), never the developer's local database.
 * The container is started once per JVM and shared by all test classes.
 */
@SpringBootTest(properties = {
        "EMAIL_USERNAME=test-sender@example.com",
        "EMAIL_PASSWORD=test-password",
        "DB_USERNAME=test",
        "DB_PASSWORD=test",
        "app.jwt.secret=test-jwt-secret-used-only-in-tests-0123456789",
        "app.github.client-id=test-client-id"
})
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

    protected static final String PASSWORD = "secret-123";

    @ServiceConnection
    protected static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0");

    static {
        MYSQL.start();
    }

    @MockBean
    protected JavaMailSender mailSender;

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected ObjectMapper objectMapper;

    @BeforeEach
    void resetDatabaseAndMail() {
        // Roles are seeded by migration V8 and must stay; everything else is wiped.
        jdbc.update("DELETE FROM replies");
        jdbc.update("DELETE FROM topics");
        jdbc.update("DELETE FROM users_roles");
        jdbc.update("DELETE FROM users");
        jdbc.update("DELETE FROM courses");

        given(mailSender.createMimeMessage())
                .willAnswer(invocation -> new MimeMessage(Session.getInstance(new Properties())));
    }

    // ---------- users and authentication ----------

    protected void registerUser(String email, String nickname) throws Exception {
        String body = """
                {
                  "email": "%s",
                  "password": "%s",
                  "fullName": "Full Name %s",
                  "nickname": "%s",
                  "shortBiography": "short bio",
                  "biography": "long bio"
                }
                """.formatted(email, PASSWORD, nickname, nickname);
        mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }

    protected String verificationCodeOf(String email) {
        return jdbc.queryForObject("SELECT verification_token FROM users WHERE email = ?", String.class, email);
    }

    protected void verifyUser(String email) throws Exception {
        mockMvc.perform(get("/verify-account").param("code", verificationCodeOf(email)))
                .andExpect(status().isOk());
    }

    protected void grantRole(String email, String roleName) {
        jdbc.update("""
                INSERT INTO users_roles (user_id, role_id)
                SELECT u.id, p.id FROM users u, roles p
                WHERE u.email = ? AND p.name = ?
                """, email, roleName);
    }

    protected void revokeRole(String email, String roleName) {
        jdbc.update("""
                DELETE up FROM users_roles up
                JOIN roles p ON p.id = up.role_id
                WHERE up.user_id = ? AND p.name = ?
                """, userIdOf(email), roleName);
    }

    protected long userIdOf(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    /** Registers, verifies and grants extra roles (on top of STUDENT). Returns an access token. */
    protected String createUserAndLogin(String email, String nickname, String... extraRoles) throws Exception {
        registerUser(email, nickname);
        verifyUser(email);
        for (String role : extraRoles) {
            grantRole(email, role);
        }
        return accessTokenOf(email, PASSWORD);
    }

    protected String accessTokenOf(String email, String password) throws Exception {
        MvcResult result = login(email, password).andExpect(status().isOk()).andReturn();
        return readJson(result).get("accessToken").asText();
    }

    protected ResultActions login(String email, String password) throws Exception {
        String body = """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);
        return mockMvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    // ---------- catalogue and content ----------

    protected long createCourse(String name, String category) {
        jdbc.update("INSERT INTO courses (name, category) VALUES (?, ?)", name, category);
        return jdbc.queryForObject("SELECT id FROM courses WHERE name = ?", Long.class, name);
    }

    protected long createTopic(String accessToken, long courseId, String title) throws Exception {
        String body = """
                {"title": "%s", "message": "Body of %s", "courseId": %d}
                """.formatted(title, title, courseId);
        MvcResult result = mockMvc.perform(post("/topics")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return readJson(result).get("id").asLong();
    }

    protected long createReply(String accessToken, long topicId, String message, String author) throws Exception {
        String body = """
                {"message": "%s", "author": "%s"}
                """.formatted(message, author);
        MvcResult result = mockMvc.perform(post("/topics/{id}/replies", topicId)
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return readJson(result).get("id").asLong();
    }

    protected JsonNode readJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    protected String topicStatus(long topicId) {
        return jdbc.queryForObject("SELECT status FROM topics WHERE id = ?", String.class, topicId);
    }

    protected int topicReplyCount(long topicId) {
        return jdbc.queryForObject("SELECT reply_count FROM topics WHERE id = ?", Integer.class, topicId);
    }
}
