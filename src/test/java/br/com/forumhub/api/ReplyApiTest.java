package br.com.forumhub.api;

import br.com.forumhub.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.matchesPattern;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Replies under /topics/{topicId}/replies: create, edit, mark as solution and delete (current behaviour). */
class ReplyApiTest extends AbstractIntegrationTest {

    private static final String ANA = "ana@example.com";
    private static final String BOB = "bob@example.com";
    private static final String INSTRUCTOR = "ins@example.com";
    private static final String MODERATOR = "mod@example.com";

    private long courseId;
    private String anaToken;   // topic author in most tests
    private String bobToken;   // replier
    private String instructorToken;
    private String moderatorToken;
    private long topicId;

    @BeforeEach
    void setUpTopic() throws Exception {
        courseId = createCourse("Spring Boot", "PROGRAMMING");
        anaToken = createUserAndLogin(ANA, "ana");
        bobToken = createUserAndLogin(BOB, "bob");
        instructorToken = createUserAndLogin(INSTRUCTOR, "ins", "INSTRUCTOR");
        moderatorToken = createUserAndLogin(MODERATOR, "mod", "MODERATOR");
        topicId = createTopic(anaToken, courseId, "reply-topic");
    }

    private String replyBody(String message, String author) {
        return """
                {"message": "%s", "author": "%s"}
                """.formatted(message, author);
    }

    // ---------- POST /topics/{topicId}/replies ----------

    @Test
    void create_authenticatedUser_returns201AndMovesTopicToAnswered() throws Exception {
        mockMvc.perform(post("/topics/{id}/replies", topicId).header("Authorization", bearer(bobToken))
                        .contentType(APPLICATION_JSON).content(replyBody("Try restarting", "bob")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/topics/" + topicId + "/replies/\\d+")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.message").value("Try restarting"))
                .andExpect(jsonPath("$.author").value("bob"))
                .andExpect(jsonPath("$.solution").value(false))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        assertThat(topicStatus(topicId)).isEqualTo("ANSWERED");
        assertThat(topicReplyCount(topicId)).isEqualTo(1);
    }

    @Test
    void create_secondReply_incrementsCounterAndKeepsStatus() throws Exception {
        createReply(bobToken, topicId, "first", "bob");
        createReply(anaToken, topicId, "second", "ana");

        assertThat(topicReplyCount(topicId)).isEqualTo(2);
        assertThat(topicStatus(topicId)).isEqualTo("ANSWERED");
    }

    @Test
    void create_authorIsTakenFromRequestBodyNotFromLoggedUser() throws Exception {
        // Current behaviour (bug): the reply author is client-supplied and can be forged.
        mockMvc.perform(post("/topics/{id}/replies", topicId).header("Authorization", bearer(bobToken))
                        .contentType(APPLICATION_JSON).content(replyBody("forged", "someone-else")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.author").value("someone-else"));
    }

    @Test
    void create_anonymous_returns403() throws Exception {
        mockMvc.perform(post("/topics/{id}/replies", topicId).contentType(APPLICATION_JSON)
                        .content(replyBody("x", "x")))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_missingFields_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/topics/{id}/replies", topicId).header("Authorization", bearer(bobToken))
                        .contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[*].field", containsInAnyOrder("message", "author")));
    }

    @Test
    void create_unknownTopic_returns400WithMessage() throws Exception {
        mockMvc.perform(post("/topics/{id}/replies", 999_999L).header("Authorization", bearer(bobToken))
                        .contentType(APPLICATION_JSON).content(replyBody("x", "bob")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Topic not found!"));
    }

    // ---------- PUT /topics/{topicId}/replies (body carries reply id) ----------

    @Test
    void update_topicAuthor_changesMessage() throws Exception {
        long replyId = createReply(bobToken, topicId, "original", "bob");

        mockMvc.perform(put("/topics/{id}/replies", topicId).header("Authorization", bearer(anaToken))
                        .contentType(APPLICATION_JSON).content("""
                                {"id": %d, "message": "edited"}
                                """.formatted(replyId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(replyId))
                .andExpect(jsonPath("$.message").value("edited"))
                .andExpect(jsonPath("$.author").value("bob"));

        assertThat(jdbc.queryForObject("SELECT message FROM replies WHERE id = ?", String.class, replyId)).isEqualTo("edited");
    }

    @Test
    void update_replyAuthorWhoIsNotTopicAuthor_returns403() throws Exception {
        // Current behaviour (bug): the permission check uses the TOPIC author, not the reply author.
        long replyId = createReply(bobToken, topicId, "original", "bob");

        mockMvc.perform(put("/topics/{id}/replies", topicId).header("Authorization", bearer(bobToken))
                        .contentType(APPLICATION_JSON).content("""
                                {"id": %d, "message": "edited"}
                                """.formatted(replyId)))
                .andExpect(status().isForbidden())
                .andExpect(content().string("You cannot edit this reply!"));
    }

    @Test
    void update_topicAuthorCanEditSomeoneElsesReply_currentBug() throws Exception {
        long replyId = createReply(bobToken, topicId, "original", "bob");

        mockMvc.perform(put("/topics/{id}/replies", topicId).header("Authorization", bearer(anaToken))
                        .contentType(APPLICATION_JSON).content("""
                                {"id": %d, "message": "rewritten by topic author"}
                                """.formatted(replyId)))
                .andExpect(status().isOk());
    }

    @Test
    void update_moderator_isAllowed() throws Exception {
        long replyId = createReply(bobToken, topicId, "original", "bob");

        mockMvc.perform(put("/topics/{id}/replies", topicId).header("Authorization", bearer(moderatorToken))
                        .contentType(APPLICATION_JSON).content("""
                                {"id": %d, "message": "moderated"}
                                """.formatted(replyId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("moderated"));
    }

    @Test
    void update_unknownReply_returns400WithMessage() throws Exception {
        mockMvc.perform(put("/topics/{id}/replies", topicId).header("Authorization", bearer(anaToken))
                        .contentType(APPLICATION_JSON).content("""
                                {"id": 999999, "message": "x"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Reply not found!"));
    }

    @Test
    void update_missingId_returns400WithFieldError() throws Exception {
        mockMvc.perform(put("/topics/{id}/replies", topicId).header("Authorization", bearer(anaToken))
                        .contentType(APPLICATION_JSON).content("""
                                {"message": "x"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[0].field").value("id"));
    }

    @Test
    void update_anonymous_returns403() throws Exception {
        mockMvc.perform(put("/topics/{id}/replies", topicId).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    // ---------- PATCH /topics/{topicId}/replies/{id} (mark as solution) ----------

    @Test
    void markSolution_topicAuthor_setsSolutionAndResolvesTopic() throws Exception {
        long replyId = createReply(bobToken, topicId, "the fix", "bob");

        mockMvc.perform(patch("/topics/{t}/replies/{r}", topicId, replyId).header("Authorization", bearer(anaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(replyId))
                .andExpect(jsonPath("$.solution").value(true));

        assertThat(topicStatus(topicId)).isEqualTo("SOLVED");
    }

    @Test
    void markSolution_instructorWhoIsNotAuthor_isAllowed() throws Exception {
        long replyId = createReply(bobToken, topicId, "the fix", "bob");

        mockMvc.perform(patch("/topics/{t}/replies/{r}", topicId, replyId).header("Authorization", bearer(instructorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solution").value(true));
    }

    @Test
    void markSolution_studentWhoIsNotAuthor_returns403() throws Exception {
        long replyId = createReply(anaToken, topicId, "the fix", "ana");

        mockMvc.perform(patch("/topics/{t}/replies/{r}", topicId, replyId).header("Authorization", bearer(bobToken)))
                .andExpect(status().isForbidden())
                .andExpect(content().string("You cannot mark this reply as the solution!"));
    }

    @Test
    void markSolution_moderatorIsAllowedThroughHierarchy() throws Exception {
        long replyId = createReply(bobToken, topicId, "the fix", "bob");

        mockMvc.perform(patch("/topics/{t}/replies/{r}", topicId, replyId).header("Authorization", bearer(moderatorToken)))
                .andExpect(status().isOk());
    }

    @Test
    void markSolution_secondSolutionOnResolvedTopic_returns400() throws Exception {
        long first = createReply(bobToken, topicId, "fix 1", "bob");
        long second = createReply(bobToken, topicId, "fix 2", "bob");
        mockMvc.perform(patch("/topics/{t}/replies/{r}", topicId, first).header("Authorization", bearer(anaToken)))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/topics/{t}/replies/{r}", topicId, second).header("Authorization", bearer(anaToken)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("The topic is already solved! You cannot mark more than one reply as the solution."));
    }

    @Test
    void markSolution_unknownReply_returns400WithMessage() throws Exception {
        mockMvc.perform(patch("/topics/{t}/replies/{r}", topicId, 999_999L).header("Authorization", bearer(anaToken)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Reply not found!"));
    }

    @Test
    void markSolution_anonymous_returns403() throws Exception {
        long replyId = createReply(bobToken, topicId, "the fix", "bob");

        mockMvc.perform(patch("/topics/{t}/replies/{r}", topicId, replyId)).andExpect(status().isForbidden());
    }

    // ---------- DELETE /topics/{topicId}/replies/{id} ----------

    @Test
    void delete_topicAuthor_removesReplyAndDecrementsCounter() throws Exception {
        long keep = createReply(bobToken, topicId, "keep", "bob");
        long remove = createReply(bobToken, topicId, "remove", "bob");

        mockMvc.perform(delete("/topics/{t}/replies/{r}", topicId, remove).header("Authorization", bearer(anaToken)))
                .andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM replies WHERE id = ?", Integer.class, remove)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM replies WHERE id = ?", Integer.class, keep)).isOne();
        assertThat(topicReplyCount(topicId)).isEqualTo(1);
        assertThat(topicStatus(topicId)).isEqualTo("ANSWERED");
    }

    @Test
    void delete_lastReply_resetsTopicToUnanswered_andTopicBecomesDeletable() throws Exception {
        long replyId = createReply(bobToken, topicId, "only", "bob");

        mockMvc.perform(delete("/topics/{t}/replies/{r}", topicId, replyId).header("Authorization", bearer(anaToken)))
                .andExpect(status().isNoContent());

        assertThat(topicStatus(topicId)).isEqualTo("UNANSWERED");
        assertThat(topicReplyCount(topicId)).isZero();
        mockMvc.perform(delete("/topics/{id}", topicId).header("Authorization", bearer(anaToken)))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_solutionWhileOtherRepliesRemain_setsTopicBackToAnswered() throws Exception {
        long solution = createReply(bobToken, topicId, "fix", "bob");
        createReply(bobToken, topicId, "other", "bob");
        mockMvc.perform(patch("/topics/{t}/replies/{r}", topicId, solution).header("Authorization", bearer(anaToken)))
                .andExpect(status().isOk());
        assertThat(topicStatus(topicId)).isEqualTo("SOLVED");

        mockMvc.perform(delete("/topics/{t}/replies/{r}", topicId, solution).header("Authorization", bearer(anaToken)))
                .andExpect(status().isNoContent());

        assertThat(topicStatus(topicId)).isEqualTo("ANSWERED");
        assertThat(topicReplyCount(topicId)).isEqualTo(1);
    }

    @Test
    void delete_replyAuthorWhoIsNotTopicAuthor_returns403() throws Exception {
        // Current behaviour (bug): the permission check uses the TOPIC author, so the reply author cannot delete it.
        long replyId = createReply(bobToken, topicId, "mine", "bob");

        mockMvc.perform(delete("/topics/{t}/replies/{r}", topicId, replyId).header("Authorization", bearer(bobToken)))
                .andExpect(status().isForbidden())
                .andExpect(content().string("You cannot delete this reply!"));
    }

    @Test
    void delete_moderator_isAllowed() throws Exception {
        long replyId = createReply(bobToken, topicId, "spam", "bob");

        mockMvc.perform(delete("/topics/{t}/replies/{r}", topicId, replyId).header("Authorization", bearer(moderatorToken)))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_unknownReply_returns400WithMessage() throws Exception {
        mockMvc.perform(delete("/topics/{t}/replies/{r}", topicId, 999_999L).header("Authorization", bearer(anaToken)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Reply not found!"));
    }

    @Test
    void delete_anonymous_returns403() throws Exception {
        long replyId = createReply(bobToken, topicId, "mine", "bob");

        mockMvc.perform(delete("/topics/{t}/replies/{r}", topicId, replyId)).andExpect(status().isForbidden());
    }
}
