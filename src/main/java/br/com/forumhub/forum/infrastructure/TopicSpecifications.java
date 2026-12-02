package br.com.forumhub.forum.infrastructure;

import br.com.forumhub.forum.domain.Topic;
import br.com.forumhub.forum.domain.TopicStatus;


import org.springframework.data.jpa.domain.Specification;

public class TopicSpecifications {

    public static Specification<Topic> hasCategory(String category) {
        return (root, query, builder) -> category == null ? null : builder.equal(root.get("category"), category);
    }

    public static Specification<Topic> hasCourseId(Long courseId) {
        return (root, query, builder) -> courseId == null ? null : builder.equal(root.get("course").get("id"), courseId);
    }

    public static Specification<Topic> isOpen() {
        return (root, query, builder) -> builder.isTrue(root.get("open"));
    }

    public static Specification<Topic> isUnanswered(Boolean unanswered) {
        return (root, query, builder) -> (unanswered == null || !unanswered) ? null : builder.equal(root.get("status"), TopicStatus.UNANSWERED);
    }

    public static Specification<Topic> isSolved(Boolean solved) {
        return (root, query, builder) -> (solved == null || !solved) ? null : builder.equal(root.get("status"), TopicStatus.SOLVED);
    }
}
