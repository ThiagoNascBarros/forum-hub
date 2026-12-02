package br.com.forumhub.api;

import br.com.forumhub.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.startsWith;

/** GET /courses is public, paged, sorted by name by default and filterable by category. */
class CourseApiTest extends AbstractIntegrationTest {

    @BeforeEach
    void seedCourses() {
        createCourse("Spring Boot", "PROGRAMMING");
        createCourse("Angular", "FRONTEND");
        createCourse("Algorithms", "PROGRAMMING");
    }

    @Test
    void list_isPublic_andSortedByNameByDefault() throws Exception {
        mockMvc.perform(get("/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[*].name", contains("Algorithms", "Angular", "Spring Boot")))
                .andExpect(jsonPath("$.content[0].id").isNumber())
                .andExpect(jsonPath("$.content[0].category").value("PROGRAMMING"))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.number").value(0));
    }

    @Test
    void list_filterByCategory_returnsOnlyMatchingCourses() throws Exception {
        mockMvc.perform(get("/courses").param("category", "PROGRAMMING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].name", contains("Algorithms", "Spring Boot")));
    }

    @Test
    void list_unknownCategory_returns500() throws Exception {
        // Current behaviour: enum binding failure falls into the generic Exception handler.
        mockMvc.perform(get("/courses").param("category", "NOPE"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(startsWith("Error: ")));
    }

    @Test
    void list_supportsPagination() throws Exception {
        mockMvc.perform(get("/courses").param("size", "2").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Spring Boot"))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.totalElements").value(3));
    }
}
