package br.com.forumhub.identity.web;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.forumhub.identity.application.GithubLoginService;

import java.net.URI;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;


@RestController
@RequestMapping("/login/github")
public class GithubLoginController {

    private final GithubLoginService service;

    public GithubLoginController(GithubLoginService service) {
        this.service = service;
    }

    @GetMapping()
    public ResponseEntity<Void> redirectToGithub() {
        var headers = new HttpHeaders();
        headers.setLocation(URI.create(service.buildAuthorizationUrl()));

        return new ResponseEntity<>(headers, HttpStatus.FOUND);
    }


}
