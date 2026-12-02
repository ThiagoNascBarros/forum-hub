package br.com.forumhub.course.web;

import br.com.forumhub.course.application.CourseService;
import br.com.forumhub.course.domain.Category;
import br.com.forumhub.course.web.response.CourseResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/courses")
public class CourseController {

    private final CourseService service;

    public CourseController(CourseService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<Page<CourseResponse>> list(@RequestParam(required = false) Category category,
                                                   @PageableDefault(size = 10, sort = {"name"}) Pageable pageable){
        var page = service.list(category, pageable);
        return ResponseEntity.ok(page.map(CourseResponse::new));
    }

}
