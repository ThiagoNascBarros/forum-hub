package br.com.forumhub.forum.application;

import br.com.forumhub.forum.application.command.CreateReplyCommand;
import br.com.forumhub.forum.application.command.UpdateReplyCommand;
import br.com.forumhub.forum.domain.Reply;
import br.com.forumhub.forum.domain.contracts.repositories.ReplyRepository;
import br.com.forumhub.identity.domain.contracts.PermissionPolicy;
import br.com.forumhub.identity.domain.User;
import br.com.forumhub.shared.domain.BusinessRuleException;
import jakarta.transaction.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ReplyService {
    private final ReplyRepository repository;
    private final TopicService topicService;
    private final PermissionPolicy permissionPolicy;

    public ReplyService(ReplyRepository repository, TopicService topicService, PermissionPolicy permissionPolicy) {
        this.repository = repository;
        this.topicService = topicService;
        this.permissionPolicy = permissionPolicy;
    }

    @Transactional
    public Reply create(CreateReplyCommand command, Long topicId) {
        var topic = topicService.findById(topicId);

        topic.registerReply();

        var reply = new Reply(command.message(), command.author(), topic);
        return repository.save(reply);
    }

    @Transactional
    public Reply update(UpdateReplyCommand command, User loggedUser) {
        var reply = findById(command.id());

        if(!permissionPolicy.canActOn(loggedUser, reply.getTopic().getAuthor(), "ROLE_MODERATOR"))
            throw new AccessDeniedException("You cannot edit this reply!");

        return reply.update(command.message());
    }

    public List<Reply> findRepliesByTopic(Long id){
        return repository.findByTopicId(id);
    }

    @Transactional
    public Reply markAsSolution(Long id, User loggedUser) {
        var reply = findById(id);

        var topic = reply.getTopic();

        if(!permissionPolicy.canActOn(loggedUser, topic.getAuthor(), "ROLE_INSTRUCTOR"))
            throw new AccessDeniedException("You cannot mark this reply as the solution!");

        topic.markAsSolved();
        return reply.markAsSolution();
    }

    @Transactional
    public void delete(Long id, User loggedUser) {
        var reply = findById(id);
        var topic = reply.getTopic();

        if(!permissionPolicy.canActOn(loggedUser, topic.getAuthor(), "ROLE_MODERATOR"))
            throw new AccessDeniedException("You cannot delete this reply!");

        repository.deleteById(id);

        topic.removeReply(reply.isSolution());
    }

    public Reply findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BusinessRuleException("Reply not found!"));
    }
}
