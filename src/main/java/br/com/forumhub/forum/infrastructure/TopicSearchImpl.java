package br.com.forumhub.forum.infrastructure;

import br.com.forumhub.forum.domain.Topic;
import br.com.forumhub.forum.domain.TopicFilter;
import br.com.forumhub.forum.domain.contracts.TopicSearch;

import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Search over topics using Specifications. Delegates to SimpleJpaRepository, the same code path
 * a derived repository method would use. Not a Spring Data fragment: it is a plain bean.
 */
@Repository
public class TopicSearchImpl implements TopicSearch {

    private final SimpleJpaRepository<Topic, Long> delegate;

    public TopicSearchImpl(EntityManager entityManager) {
        this.delegate = new SimpleJpaRepository<>(Topic.class, entityManager);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Topic> search(TopicFilter filter, Pageable pageable) {
        Specification<Topic> spec = Specification.where(TopicSpecifications.isOpen())
                .and(TopicSpecifications.hasCategory(filter.category()))
                .and(TopicSpecifications.hasCourseId(filter.courseId()))
                .and(TopicSpecifications.isUnanswered(filter.unanswered()))
                .and(TopicSpecifications.isSolved(filter.solved()));

        return delegate.findAll(spec, pageable);
    }
}
