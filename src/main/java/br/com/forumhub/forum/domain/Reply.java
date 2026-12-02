package br.com.forumhub.forum.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "replies")
public class Reply {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String message;
    private String author;
    private LocalDateTime createdAt;
    private Boolean solution;

    @ManyToOne
    @JoinColumn(name = "topic_id")
    private Topic topic;

    @Deprecated
    public Reply(){}

    public Reply(String message, String author, Topic topic) {
        this.message = message;
        this.author = author;
        this.createdAt = LocalDateTime.now();
        this.solution = false;
        this.topic = topic;
    }

    public Long getId() {
        return id;
    }

    public String getMessage() {
        return message;
    }

    public String getAuthor() {
        return author;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Boolean isSolution() {
        return solution;
    }

    public Topic getTopic() {
        return topic;
    }

    public Reply update(String message) {
        this.message = message;
        return this;
    }

    public Reply markAsSolution() {
        this.solution = true;
        return this;
    }
}
