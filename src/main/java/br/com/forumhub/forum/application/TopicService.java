package br.com.forumhub.forum.application;

import br.com.forumhub.course.application.CourseService;
import br.com.forumhub.forum.application.command.CreateTopicCommand;
import br.com.forumhub.forum.application.command.UpdateTopicCommand;
import br.com.forumhub.forum.domain.Topic;
import br.com.forumhub.forum.domain.TopicFilter;
import br.com.forumhub.forum.domain.contracts.repositories.TopicRepository;
import br.com.forumhub.forum.domain.contracts.TopicSearch;
import br.com.forumhub.identity.domain.contracts.PermissionPolicy;
import br.com.forumhub.identity.domain.User;
import br.com.forumhub.shared.domain.BusinessRuleException;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class TopicService {

    private final TopicRepository repository;
    private final TopicSearch search;
    private final CourseService courseService;
    private final PermissionPolicy permissionPolicy;

    public TopicService(TopicRepository repository, TopicSearch search, CourseService courseService, PermissionPolicy permissionPolicy) {
        this.repository = repository;
        this.search = search;
        this.courseService = courseService;
        this.permissionPolicy = permissionPolicy;
    }

    @Transactional
    public Topic create(CreateTopicCommand command, User author) {
        var course = courseService.findById(command.courseId());
        var topic = new Topic(command.title(), command.message(), course, author);
        return repository.save(topic);
    }

    public Page<Topic> list(TopicFilter filter, Pageable pageable) {
        return search.search(filter, pageable);
    }

    @Transactional
    public Topic update(UpdateTopicCommand command, User loggedUser) {
        var topic = findById(command.id());

        if(!permissionPolicy.canActOn(loggedUser, topic.getAuthor(), "ROLE_MODERATOR"))
            throw new AccessDeniedException("You cannot edit this topic!");

        var course = courseService.findById(command.courseId());
        return topic.update(command.title(), command.message(), course);
    }

    @Transactional
    public void delete(Long id, User loggedUser) {
        var topic = findById(id);

        if(!permissionPolicy.canActOn(loggedUser, topic.getAuthor(), "ROLE_MODERATOR"))
            throw new AccessDeniedException("You cannot delete this topic!");

        topic.ensureCanBeDeleted();
        repository.deleteById(id);
    }

    public Topic findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BusinessRuleException("Topic not found!"));
    }

    @Transactional
    public void close(Long id) {
        var topic = findById(id);
        topic.close();
    }
}
