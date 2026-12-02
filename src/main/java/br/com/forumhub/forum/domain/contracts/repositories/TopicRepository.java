package br.com.forumhub.forum.domain.contracts.repositories;

import br.com.forumhub.forum.domain.Topic;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TopicRepository extends JpaRepository<Topic, Long> {
}
