package br.com.forumhub.forum.domain;

import br.com.forumhub.course.domain.Category;
import br.com.forumhub.course.domain.Course;
import br.com.forumhub.identity.domain.User;
import br.com.forumhub.shared.domain.BusinessRuleException;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "topics")
public class Topic {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    private String message;
    @ManyToOne
    @JoinColumn(name="author_id")
    private User author;
    private LocalDateTime createdAt;
    @Enumerated(EnumType.STRING)
    private TopicStatus status;
    private Boolean open;
    private Integer replyCount;
    @Enumerated(EnumType.STRING)
    private Category category;

    @ManyToOne
    @JoinColumn(name = "course_id")
    private Course course;

    @Deprecated
    public Topic(){}

    public Topic(String title, String message, Course course, User author) {
        this.title = title;
        this.message = message;
        this.author = author;
        this.createdAt = LocalDateTime.now();
        this.status = TopicStatus.UNANSWERED;
        this.open = true;
        this.replyCount = 0;
        this.category = course.getCategory();
        this.course = course;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public User getAuthor() {
        return author;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public TopicStatus getStatus() {
        return status;
    }

    public Course getCourse() {
        return course;
    }

    public Integer getReplyCount() {
        return replyCount;
    }

    public Topic update(String title, String message, Course course) {
        if(title != null){
            this.title = title;
        }
        if(message != null){
            this.message = message;
        }
        if(course != null){
            this.course = course;
        }
        return this;
    }

    /** Refuses if the topic is closed; otherwise registers the reply. */
    public void registerReply() {
        if(!isOpen()) {
            throw new BusinessRuleException("The topic is closed! You cannot add more replies.");
        }
        if(replyCount == 0) {
            this.status = TopicStatus.ANSWERED;
        }
        this.replyCount++;
    }

    /** Recalculates status and counter after a reply is removed. */
    public void removeReply(Boolean wasSolution) {
        this.replyCount--;
        if(this.replyCount == 0) {
            this.status = TopicStatus.UNANSWERED;
        } else if(wasSolution) {
            this.status = TopicStatus.ANSWERED;
        }
    }

    /** Refuses if the topic is already solved. */
    public void markAsSolved() {
        if(this.status == TopicStatus.SOLVED) {
            throw new BusinessRuleException("The topic is already solved! You cannot mark more than one reply as the solution.");
        }
        this.status = TopicStatus.SOLVED;
    }

    /** A topic can only be deleted while it has no answers. */
    public void ensureCanBeDeleted() {
        if(this.status != TopicStatus.UNANSWERED) {
            throw new BusinessRuleException("You cannot delete a topic that has already been answered.");
        }
    }

    public void close() {
        this.open = false;
    }

    public boolean isOpen() {
        return this.open;
    }
}
