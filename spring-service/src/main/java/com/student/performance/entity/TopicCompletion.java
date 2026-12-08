package com.student.performance.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * A topic the student has marked as completed from its video panel.
 *
 * <p>One row per student and topic: marking the same topic again only updates
 * nothing and returns the existing completion, so the "Completed" badge in My
 * Subjects stays stable however many videos the student finishes.
 */
@Entity
@Table(name = "topic_completions",
        uniqueConstraints = @UniqueConstraint(name = "uq_topic_completion",
                columnNames = {"student_id", "topic_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TopicCompletion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "completion_id")
    private Long completionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id", nullable = false)
    private Topic topic;

    @Column(name = "completed_at", nullable = false)
    private LocalDateTime completedAt;

    @PrePersist
    void onCreate() {
        if (completedAt == null) {
            completedAt = LocalDateTime.now();
        }
    }
}
