package br.com.forumhub.forum.web.response;

import br.com.forumhub.forum.domain.Reply;
import br.com.forumhub.forum.domain.Topic;

import java.util.List;

public record TopicDetailsResponse(TopicResponse topic, List<ReplyResponse> replies) {
    public TopicDetailsResponse(Topic topic, List<Reply> replies) {
        this(new TopicResponse(topic), replies.stream().map(ReplyResponse::new).toList());
    }
}
