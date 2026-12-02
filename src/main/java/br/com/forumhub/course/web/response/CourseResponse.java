package br.com.forumhub.course.web.response;

import br.com.forumhub.course.domain.Category;
import br.com.forumhub.course.domain.Course;

public record CourseResponse(
        Long id,
        String name,
        Category category) {
    public CourseResponse(Course course) {
        this(course.getId(), course.getName(), course.getCategory());
    }
}
