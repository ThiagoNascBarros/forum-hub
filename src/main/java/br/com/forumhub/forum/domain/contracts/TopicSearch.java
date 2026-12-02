package br.com.forumhub.forum.domain.contracts;

import br.com.forumhub.forum.domain.Topic;
import br.com.forumhub.forum.domain.TopicFilter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TopicSearch {
    Page<Topic> search(TopicFilter filter, Pageable pageable);
}
