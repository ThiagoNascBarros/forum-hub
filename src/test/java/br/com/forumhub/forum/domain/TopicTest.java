package br.com.forumhub.forum.domain;

import br.com.forumhub.course.domain.Category;
import br.com.forumhub.course.domain.Course;
import br.com.forumhub.identity.domain.User;
import br.com.forumhub.shared.domain.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TopicTest {

    private static Topic newTopic() {
        var course = new Course();
        ReflectionTestUtils.setField(course, "category", Category.PROGRAMMING);
        var author = new User();
        ReflectionTestUtils.setField(author, "id", 1L);
        return new Topic("Title", "Message", course, author);
    }

    @Test
    void newTopicIsOpenUnansweredWithNoReplies() {
        var topic = newTopic();

        assertThat(topic.isOpen()).isTrue();
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.UNANSWERED);
        assertThat(topic.getReplyCount()).isZero();
    }

    @Test
    void firstReplyMovesTopicToAnsweredAndCountsIt() {
        var topic = newTopic();

        topic.registerReply();

        assertThat(topic.getStatus()).isEqualTo(TopicStatus.ANSWERED);
        assertThat(topic.getReplyCount()).isEqualTo(1);
    }

    @Test
    void laterRepliesOnlyIncrementTheCounter() {
        var topic = newTopic();
        topic.registerReply();
        topic.registerReply();

        topic.registerReply();

        assertThat(topic.getStatus()).isEqualTo(TopicStatus.ANSWERED);
        assertThat(topic.getReplyCount()).isEqualTo(3);
    }

    @Test
    void closedTopicRefusesReplyAndStaysUnchanged() {
        var topic = newTopic();
        topic.close();

        assertThatThrownBy(topic::registerReply)
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The topic is closed! You cannot add more replies.");
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.UNANSWERED);
        assertThat(topic.getReplyCount()).isZero();
    }

    @Test
    void markAsSolvedSetsSolvedOnce() {
        var topic = newTopic();
        topic.registerReply();

        topic.markAsSolved();

        assertThat(topic.getStatus()).isEqualTo(TopicStatus.SOLVED);
        assertThatThrownBy(topic::markAsSolved)
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The topic is already solved! You cannot mark more than one reply as the solution.");
    }

    @Test
    void removingLastReplyMakesTopicUnansweredWhateverItWas() {
        var topic = newTopic();
        topic.registerReply();

        topic.removeReply(true);

        assertThat(topic.getStatus()).isEqualTo(TopicStatus.UNANSWERED);
        assertThat(topic.getReplyCount()).isZero();
    }

    @Test
    void removingSolutionWhileOthersRemainMakesTopicAnswered() {
        var topic = newTopic();
        topic.registerReply();
        topic.registerReply();
        topic.markAsSolved();

        topic.removeReply(true);

        assertThat(topic.getStatus()).isEqualTo(TopicStatus.ANSWERED);
        assertThat(topic.getReplyCount()).isEqualTo(1);
    }

    @Test
    void removingNonSolutionWhileOthersRemainKeepsStatus() {
        var topic = newTopic();
        topic.registerReply();
        topic.registerReply();
        topic.markAsSolved();

        topic.removeReply(false);

        assertThat(topic.getStatus()).isEqualTo(TopicStatus.SOLVED);
        assertThat(topic.getReplyCount()).isEqualTo(1);
    }

    @Test
    void unansweredTopicCanBeDeleted() {
        var topic = newTopic();

        topic.ensureCanBeDeleted();
    }

    @Test
    void answeredTopicCannotBeDeleted() {
        var topic = newTopic();
        topic.registerReply();

        assertThatThrownBy(topic::ensureCanBeDeleted)
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("You cannot delete a topic that has already been answered.");
    }

    @Test
    void updateChangesOnlyProvidedFields() {
        var topic = newTopic();

        topic.update(null, "New message", null);

        assertThat(topic.getTitle()).isEqualTo("Title");
        assertThat(topic.getMessage()).isEqualTo("New message");
    }
}
