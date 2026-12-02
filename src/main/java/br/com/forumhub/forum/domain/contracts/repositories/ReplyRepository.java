package br.com.forumhub.forum.domain.contracts.repositories;

import br.com.forumhub.forum.domain.Reply;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReplyRepository extends JpaRepository<Reply, Long> {
    List<Reply> findByTopicId(Long id);
}
