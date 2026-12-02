package br.com.forumhub.course.application;

import br.com.forumhub.course.domain.Category;
import br.com.forumhub.course.domain.Course;
import br.com.forumhub.course.domain.contracts.repositories.CourseRepository;
import br.com.forumhub.shared.domain.BusinessRuleException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class CourseService {

    private final CourseRepository repository;

    public CourseService(CourseRepository repository) {
        this.repository = repository;
    }

    public Course findById(Long id) {
        return repository.findById(id).orElseThrow(() -> new BusinessRuleException("Course not found!"));
    }

    public Page<Course> list(Category category, Pageable pageable) {
        if(category != null)
            return repository.findByCategory(category, pageable);
        return repository.findAll(pageable);

    }
}
