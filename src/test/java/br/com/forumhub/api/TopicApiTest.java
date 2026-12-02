package br.com.forumhub.api;

import br.com.forumhub.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.matchesPattern;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;

/** Topics: create, list with every filter, detail, update, close and delete (current behaviour). */
class TopicApiTest extends AbstractIntegrationTest {

    private static final String ANA = "ana@example.com";
    private static final String BOB = "bob@example.com";
    private static final String INSTRUCTOR = "ins@example.com";
    private static final String MODERATOR = "mod@example.com";
    private static final String ADMIN = "admin@example.com";

    private long springCourseId;
    private long angularCourseId;
    private String anaToken;
    private String bobToken;
    private String instructorToken;
    private String moderatorToken;
    private String adminToken;

    @BeforeEach
    void setUpUsersAndCourses() throws Exception {
        springCourseId = createCourse("Spring Boot", "PROGRAMMING");
        angularCourseId = createCourse("Angular", "FRONTEND");
        anaToken = createUserAndLogin(ANA, "ana");
        bobToken = createUserAndLogin(BOB, "bob");
        instructorToken = createUserAndLogin(INSTRUCTOR, "ins", "INSTRUCTOR");
        moderatorToken = createUserAndLogin(MODERATOR, "mod", "MODERATOR");
        adminToken = createUserAndLogin(ADMIN, "admin", "ADMIN");
    }

    private String createTopicBody(String title, long courseId) {
        return """
                {"title": "%s", "message": "Body of %s", "courseId": %d}
                """.formatted(title, title, courseId);
    }

    // ---------- POST /topics ----------

    @Test
    void create_student_returns201WithTopicSummary() throws Exception {
        mockMvc.perform(post("/topics").header("Authorization", bearer(anaToken))
                        .contentType(APPLICATION_JSON).content(createTopicBody("How to start", springCourseId)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/topics/\\d+")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("How to start"))
                .andExpect(jsonPath("$.message").value("Body of How to start"))
                .andExpect(jsonPath("$.author").value("ana"))
                .andExpect(jsonPath("$.status").value("UNANSWERED"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.replyCount").value(0))
                .andExpect(jsonPath("$.course").value("Spring Boot"));

        // Category is copied from the course; topic is open.
        assertThat(jdbc.queryForObject("SELECT category FROM topics WHERE title = 'How to start'", String.class))
                .isEqualTo("PROGRAMMING");
        assertThat(jdbc.queryForObject("SELECT open FROM topics WHERE title = 'How to start'", Boolean.class)).isTrue();
    }

    @Test
    void create_anonymous_returns403() throws Exception {
        mockMvc.perform(post("/topics").contentType(APPLICATION_JSON)
                        .content(createTopicBody("x", springCourseId)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_userWithoutStudentRole_returns403() throws Exception {
        revokeRole(BOB, "STUDENT");

        mockMvc.perform(post("/topics").header("Authorization", bearer(bobToken))
                        .contentType(APPLICATION_JSON).content(createTopicBody("x", springCourseId)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_missingCourseId_returns400WithFieldError() throws Exception {
        mockMvc.perform(post("/topics").header("Authorization", bearer(anaToken))
                        .contentType(APPLICATION_JSON).content("""
                                {"title": "x", "message": "y"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[0].field").value("courseId"));
    }

    @Test
    void create_unknownCourse_returns400WithMessage() throws Exception {
        mockMvc.perform(post("/topics").header("Authorization", bearer(anaToken))
                        .contentType(APPLICATION_JSON).content(createTopicBody("x", 999_999L)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Course not found!"));
    }

    // ---------- GET /topics (public, paged) ----------

    @Test
    void list_isPublic_andDefaultsToCreationDateAscending() throws Exception {
        long older = createTopic(anaToken, springCourseId, "older");
        long newer = createTopic(anaToken, springCourseId, "newer");
        jdbc.update("UPDATE topics SET created_at = ? WHERE id = ?", LocalDateTime.now().minusDays(2), older);
        jdbc.update("UPDATE topics SET created_at = ? WHERE id = ?", LocalDateTime.now().minusDays(1), newer);

        mockMvc.perform(get("/topics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].title", contains("older", "newer")))
                .andExpect(jsonPath("$.content[0].author").value("ana"))
                .andExpect(jsonPath("$.content[0].course").value("Spring Boot"));
    }

    @Test
    void list_filterByCourse_returnsOnlyThatCourse() throws Exception {
        createTopic(anaToken, springCourseId, "spring-topic");
        createTopic(anaToken, angularCourseId, "angular-topic");

        mockMvc.perform(get("/topics").param("courseId", String.valueOf(angularCourseId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", contains("angular-topic")));
    }

    @Test
    void list_filterByCategory_matchesEnumColumnEvenThoughFilterUsesString() throws Exception {
        // Current behaviour: the filter compares the Category enum column with a String; Hibernate coerces it, so it works.
        createTopic(anaToken, springCourseId, "spring-topic");
        createTopic(anaToken, angularCourseId, "angular-topic");

        mockMvc.perform(get("/topics").param("category", "PROGRAMMING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", contains("spring-topic")));
    }

    @Test
    void list_filterByUnknownCategory_returnsEmptyPage() throws Exception {
        createTopic(anaToken, springCourseId, "spring-topic");

        mockMvc.perform(get("/topics").param("category", "NOPE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void list_unansweredTrue_returnsOnlyUnansweredTopics() throws Exception {
        long unanswered = createTopic(anaToken, springCourseId, "unanswered");
        long answered = createTopic(anaToken, springCourseId, "answered");
        createReply(bobToken, answered, "an answer", "bob");

        mockMvc.perform(get("/topics").param("unanswered", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", contains("unanswered")))
                .andExpect(jsonPath("$.content[0].id").value(unanswered));
    }

    @Test
    void list_unansweredFalse_appliesNoFilter() throws Exception {
        createTopic(anaToken, springCourseId, "unanswered");
        long answered = createTopic(anaToken, springCourseId, "answered");
        createReply(bobToken, answered, "an answer", "bob");

        mockMvc.perform(get("/topics").param("unanswered", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void list_solvedTrue_returnsOnlySolvedTopics() throws Exception {
        createTopic(anaToken, springCourseId, "unanswered");
        long solved = createTopic(anaToken, springCourseId, "solved");
        long replyId = createReply(bobToken, solved, "the fix", "bob");
        mockMvc.perform(patch("/topics/{t}/replies/{r}", solved, replyId)
                        .header("Authorization", bearer(anaToken)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/topics").param("solved", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", contains("solved")))
                .andExpect(jsonPath("$.content[0].status").value("SOLVED"));
    }

    @Test
    void list_hidesClosedTopics() throws Exception {
        long closed = createTopic(anaToken, springCourseId, "closed");
        createTopic(anaToken, springCourseId, "open");
        mockMvc.perform(patch("/topics/{id}", closed).header("Authorization", bearer(moderatorToken)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/topics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", contains("open")));
    }

    // ---------- GET /topics/{id} ----------

    @Test
    void detail_isPublic_andIncludesRepliesInDetailWrapper() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "detail-topic");
        createReply(bobToken, topicId, "first reply", "bob");

        mockMvc.perform(get("/topics/{id}", topicId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topic.id").value(topicId))
                .andExpect(jsonPath("$.topic.title").value("detail-topic"))
                .andExpect(jsonPath("$.topic.author").value("ana"))
                .andExpect(jsonPath("$.topic.replyCount").value(1))
                .andExpect(jsonPath("$.replies", hasSize(1)))
                .andExpect(jsonPath("$.replies[0].message").value("first reply"))
                .andExpect(jsonPath("$.replies[0].author").value("bob"))
                .andExpect(jsonPath("$.replies[0].solution").value(false))
                .andExpect(jsonPath("$.replies[0].createdAt").isNotEmpty());
    }

    @Test
    void detail_closedTopicIsStillReadable() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "closed-topic");
        mockMvc.perform(patch("/topics/{id}", topicId).header("Authorization", bearer(moderatorToken)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/topics/{id}", topicId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topic.title").value("closed-topic"));
    }

    @Test
    void detail_unknownTopic_returns400NotA404() throws Exception {
        // Current behaviour: "not found" is a business-rule exception, so it maps to 400.
        mockMvc.perform(get("/topics/{id}", 999_999L))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Topic not found!"));
    }

    // ---------- PUT /topics ----------

    @Test
    void update_author_changesProvidedFieldsOnly() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "old-title");

        mockMvc.perform(put("/topics").header("Authorization", bearer(anaToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"id": %d, "title": "new-title", "courseId": %d}
                                """.formatted(topicId, angularCourseId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("new-title"))
                .andExpect(jsonPath("$.message").value("Body of old-title"))
                .andExpect(jsonPath("$.course").value("Angular"));
    }

    @Test
    void update_byAnotherStudent_returns403WithMessage() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "ana-topic");

        mockMvc.perform(put("/topics").header("Authorization", bearer(bobToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"id": %d, "title": "hijacked", "courseId": %d}
                                """.formatted(topicId, springCourseId)))
                .andExpect(status().isForbidden())
                .andExpect(content().string("You cannot edit this topic!"));
    }

    @Test
    void update_byModerator_isAllowedOnAnyTopic() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "ana-topic");

        mockMvc.perform(put("/topics").header("Authorization", bearer(moderatorToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"id": %d, "title": "moderated", "courseId": %d}
                                """.formatted(topicId, springCourseId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("moderated"));
    }

    @Test
    void update_withoutCursoId_returns500() throws Exception {
        // Current behaviour (bug): courseId is optional in the DTO but findById(null) throws.
        long topicId = createTopic(anaToken, springCourseId, "ana-topic");

        mockMvc.perform(put("/topics").header("Authorization", bearer(anaToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"id": %d, "title": "no course"}
                                """.formatted(topicId)))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(startsWith("Error: ")));
    }

    @Test
    void update_unknownCourse_returns400WithMessage() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "ana-topic");

        mockMvc.perform(put("/topics").header("Authorization", bearer(anaToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"id": %d, "courseId": 999999}
                                """.formatted(topicId)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Course not found!"));
    }

    @Test
    void update_unknownTopic_returns400WithMessage() throws Exception {
        mockMvc.perform(put("/topics").header("Authorization", bearer(anaToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"id": 999999, "courseId": %d}
                                """.formatted(springCourseId)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Topic not found!"));
    }

    @Test
    void update_missingId_returns400WithFieldError() throws Exception {
        mockMvc.perform(put("/topics").header("Authorization", bearer(anaToken)).contentType(APPLICATION_JSON)
                        .content("""
                                {"title": "x", "courseId": %d}
                                """.formatted(springCourseId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[0].field").value("id"));
    }

    @Test
    void update_anonymous_returns403() throws Exception {
        mockMvc.perform(put("/topics").contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    // ---------- PATCH /topics/{id} (close, MODERATOR) ----------

    @Test
    void close_moderator_returns204AndClosesTopic() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "to-close");

        mockMvc.perform(patch("/topics/{id}", topicId).header("Authorization", bearer(moderatorToken)))
                .andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT open FROM topics WHERE id = ?", Boolean.class, topicId)).isFalse();
    }

    @Test
    void close_admin_isAllowedThroughRoleHierarchy() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "to-close");

        mockMvc.perform(patch("/topics/{id}", topicId).header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());
    }

    @Test
    void close_instructor_returns403() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "to-close");

        mockMvc.perform(patch("/topics/{id}", topicId).header("Authorization", bearer(instructorToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void close_topicAuthorWithoutModeratorRole_returns403() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "to-close");

        mockMvc.perform(patch("/topics/{id}", topicId).header("Authorization", bearer(anaToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void close_unknownTopic_returns400WithMessage() throws Exception {
        mockMvc.perform(patch("/topics/{id}", 999_999L).header("Authorization", bearer(moderatorToken)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Topic not found!"));
    }

    @Test
    void close_thenReplyIsRejected() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "to-close");
        mockMvc.perform(patch("/topics/{id}", topicId).header("Authorization", bearer(moderatorToken)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/topics/{id}/replies", topicId).header("Authorization", bearer(bobToken))
                        .contentType(APPLICATION_JSON).content("""
                                {"message": "late", "author": "bob"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("The topic is closed! You cannot add more replies."));
    }

    // ---------- DELETE /topics/{id} ----------

    @Test
    void delete_author_removesUnansweredTopic() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "to-delete");

        mockMvc.perform(delete("/topics/{id}", topicId).header("Authorization", bearer(anaToken)))
                .andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM topics WHERE id = ?", Integer.class, topicId)).isZero();
    }

    @Test
    void delete_answeredTopic_returns400AndKeepsTopic() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "answered");
        createReply(bobToken, topicId, "reply", "bob");

        mockMvc.perform(delete("/topics/{id}", topicId).header("Authorization", bearer(anaToken)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("You cannot delete a topic that has already been answered."));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM topics WHERE id = ?", Integer.class, topicId)).isOne();
    }

    @Test
    void delete_byAnotherStudent_returns403WithMessage() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "ana-topic");

        mockMvc.perform(delete("/topics/{id}", topicId).header("Authorization", bearer(bobToken)))
                .andExpect(status().isForbidden())
                .andExpect(content().string("You cannot delete this topic!"));
    }

    @Test
    void delete_byModerator_removesAnyUnansweredTopic() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "ana-topic");

        mockMvc.perform(delete("/topics/{id}", topicId).header("Authorization", bearer(moderatorToken)))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_unknownTopic_returns400WithMessage() throws Exception {
        mockMvc.perform(delete("/topics/{id}", 999_999L).header("Authorization", bearer(anaToken)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Topic not found!"));
    }

    @Test
    void delete_anonymous_returns403() throws Exception {
        long topicId = createTopic(anaToken, springCourseId, "ana-topic");

        mockMvc.perform(delete("/topics/{id}", topicId)).andExpect(status().isForbidden());
        assertThat(jdbc.queryForList("SELECT id FROM topics", Long.class)).contains(topicId);
    }
}
