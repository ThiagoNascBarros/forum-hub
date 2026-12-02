package br.com.forumhub.course.domain.contracts.repositories;

import br.com.forumhub.course.domain.Category;
import br.com.forumhub.course.domain.Course;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<Course, Long> {
    Page<Course> findByCategory(Category category, Pageable pageable);
}
