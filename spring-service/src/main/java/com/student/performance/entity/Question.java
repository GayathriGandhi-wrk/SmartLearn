package com.student.performance.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "questions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "question_id")
    private Long questionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id", nullable = false)
    private Topic topic;

    @Column(name = "question_text", nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Column(name = "option_a", nullable = false, length = 500)
    private String optionA;

    @Column(name = "option_b", nullable = false, length = 500)
    private String optionB;

    @Column(name = "option_c", nullable = false, length = 500)
    private String optionC;

    @Column(name = "option_d", nullable = false, length = 500)
    private String optionD;

    @Enumerated(EnumType.STRING)
    @Column(name = "correct_answer", nullable = false, length = 1)
    private Answer correctAnswer;

    /**
     * The expected answer for written question types (FILL_BLANK, SHORT_ANSWER).
     * Null for MCQ, where {@link #correctAnswer} holds the letter.
     */
    @Column(name = "correct_text", length = 500)
    private String correctText;

    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Difficulty difficulty = Difficulty.BEGINNER;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal marks = BigDecimal.ONE;

    @Column(name = "question_type", nullable = false, length = 30)
    private String questionType = "MCQ";

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 10)
    private Source source = Source.SEED;

    @Column(name = "content_hash", length = 64)
    private String contentHash;

    @Column(name = "source_resource", length = 255)
    private String sourceResource;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public enum Answer { A, B, C, D }

    public enum Difficulty { BEGINNER, INTERMEDIATE, ADVANCED }

    public enum Source { SEED, AI }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
