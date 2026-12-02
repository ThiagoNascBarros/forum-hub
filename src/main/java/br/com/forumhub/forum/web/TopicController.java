package br.com.forumhub.forum.web;

import br.com.forumhub.forum.application.ReplyService;
import br.com.forumhub.forum.application.TopicService;
import br.com.forumhub.forum.domain.TopicFilter;
import br.com.forumhub.forum.web.request.CreateTopicRequest;
import br.com.forumhub.forum.web.request.UpdateTopicRequest;
import br.com.forumhub.forum.web.response.TopicDetailsResponse;
import br.com.forumhub.forum.web.response.TopicResponse;
import br.com.forumhub.identity.domain.User;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("topics")
public class TopicController {
    private final TopicService service;
    private final ReplyService replyService;

    public TopicController(TopicService service, ReplyService replyService) {
        this.service = service;
        this.replyService = replyService;
    }

    @PostMapping
    public ResponseEntity<TopicResponse> create(@RequestBody @Valid CreateTopicRequest request, UriComponentsBuilder uriBuilder, @AuthenticationPrincipal User author){
        var topic = service.create(request.toCommand(), author);
        var uri = uriBuilder.path("/topics/{id}").buildAndExpand(topic.getId()).toUri();
        return ResponseEntity.created(uri).body(new TopicResponse(topic));
    }

    @GetMapping
    public ResponseEntity<Page<TopicResponse>> list(
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false, name = "unanswered") Boolean unanswered,
            @RequestParam(required = false) Boolean solved,
            @PageableDefault(size = 10, sort = {"createdAt"}) Pageable pageable){

        var filter = new TopicFilter(category, courseId, unanswered, solved);
        var page = service.list(filter, pageable);
        return ResponseEntity.ok(page.map(TopicResponse::new));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TopicDetailsResponse> details(@PathVariable Long id){
        var topic = service.findById(id);
        var replies = replyService.findRepliesByTopic(id);
        return ResponseEntity.ok(new TopicDetailsResponse(topic, replies));
    }

    @PutMapping
    public ResponseEntity<TopicResponse> update(@RequestBody @Valid UpdateTopicRequest request, @AuthenticationPrincipal User loggedUser){
        var topic = service.update(request.toCommand(), loggedUser);
        return ResponseEntity.ok(new TopicResponse(topic));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<Void> close(@PathVariable Long id){
        service.close(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User loggedUser){
        service.delete(id, loggedUser);
        return ResponseEntity.noContent().build();
    }

}
