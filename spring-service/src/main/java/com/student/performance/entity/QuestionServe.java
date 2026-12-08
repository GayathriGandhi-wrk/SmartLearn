package com.student.performance.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Records that a question has been handed to a student by the topic-learning
 * flow, so the same question is never offered to them a second time.
 */
@Entity
@Table(name = "question_serves")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class QuestionServe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "serve_id")
    private Long serveId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "served_at", nullable = false)
    private LocalDateTime servedAt;

    @PrePersist
    void onCreate() {
        if (servedAt == null) {
            servedAt = LocalDateTime.now();
        }
    }
}
