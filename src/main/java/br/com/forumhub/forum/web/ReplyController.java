package br.com.forumhub.forum.web;

import br.com.forumhub.forum.application.ReplyService;
import br.com.forumhub.forum.web.request.CreateReplyRequest;
import br.com.forumhub.forum.web.request.UpdateReplyRequest;
import br.com.forumhub.forum.web.response.ReplyResponse;
import br.com.forumhub.identity.domain.User;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("topics/{topicId}/replies")
public class ReplyController {

    private final ReplyService service;

    public ReplyController(ReplyService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ReplyResponse> create(@PathVariable Long topicId, @RequestBody @Valid CreateReplyRequest request, UriComponentsBuilder uriBuilder){
        var reply = service.create(request.toCommand(), topicId);
        var uri = uriBuilder.path("topics/{topicId}/replies/{id}").buildAndExpand(reply.getTopic().getId(), reply.getId()).toUri();
        return ResponseEntity.created(uri).body(new ReplyResponse(reply));
    }

    @PutMapping
    public ResponseEntity<ReplyResponse> update(@RequestBody @Valid UpdateReplyRequest request, @AuthenticationPrincipal User loggedUser){
        var reply = service.update(request.toCommand(), loggedUser);
        return ResponseEntity.ok(new ReplyResponse(reply));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ReplyResponse> markAsSolution(@PathVariable Long id, @AuthenticationPrincipal User loggedUser){
        var reply = service.markAsSolution(id, loggedUser);
        return ResponseEntity.ok(new ReplyResponse(reply));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User loggedUser){
        service.delete(id, loggedUser);
        return ResponseEntity.noContent().build();
    }
}
