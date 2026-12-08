package com.student.performance.repository;

import com.student.performance.entity.Question;
import com.student.performance.entity.Topic;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    List<Question> findByTopic(Topic topic);

    List<Question> findByTopic_Subject_SubjectId(Long subjectId);
    @Query("SELECT q FROM Question q WHERE q.difficulty = :difficulty AND q.active = true ORDER BY RAND()")
    List<Question> findRandomByDifficulty(@Param("difficulty") Question.Difficulty difficulty);

    @Query("SELECT q FROM Question q WHERE q.topic.subject.id = :subjectId AND q.difficulty = :difficulty AND q.active = true ORDER BY RAND()")
    List<Question> findRandomBySubjectAndDifficulty(@Param("subjectId") Long subjectId,
                                                     @Param("difficulty") Question.Difficulty difficulty);

    @Query("SELECT q FROM Question q WHERE q.topic.id = :topicId AND q.active = true ORDER BY RAND()")
    List<Question> findRandomByTopic(@Param("topicId") Long topicId);

    @Query("SELECT q FROM Question q WHERE q.topic.id = :topicId AND q.difficulty = :difficulty AND q.active = true ORDER BY RAND()")
    List<Question> findRandomByTopicAndDifficulty(@Param("topicId") Long topicId,
                                                   @Param("difficulty") Question.Difficulty difficulty);

    @Query("SELECT COUNT(q) FROM Question q WHERE q.difficulty = :difficulty AND q.active = true")
    long countByDifficulty(@Param("difficulty") Question.Difficulty difficulty);

    @Query("SELECT COUNT(q) FROM Question q WHERE q.active = true")
    long countActive();

    /** Questions in a topic the student has already been served, for de-duplication. */
    @Query("""
            SELECT q.questionText FROM Question q
              JOIN QuestionServe s ON s.question = q
             WHERE s.student.id = :studentId AND q.topic.id = :topicId
            """)
    List<String> findServedTextsForStudent(@Param("studentId") Long studentId,
                                           @Param("topicId") Long topicId);

    /** Any question in the DB with the same normalised text, so the pool stays clean. */
    boolean existsByContentHash(String contentHash);

    @Query("SELECT q FROM Question q WHERE q.topic.id = :topicId AND q.active = true ORDER BY RAND()")
    List<Question> findByTopicActive(@Param("topicId") Long topicId);

    /**
     * Multiple-choice questions from the rest of a subject's bank, used to top up
     * a learned test when its own topic has too few. Only complete MCQs are
     * returned, because the Adaptive Test screen always renders four options.
     */
    @Query("""
            SELECT q FROM Question q
             WHERE q.topic.subject.id = :subjectId
               AND q.active = true
               AND q.questionType = 'MCQ'
               AND q.optionA <> '' AND q.optionB <> '' AND q.optionC <> '' AND q.optionD <> ''
             ORDER BY RAND()
            """)
    List<Question> findMcqBySubject(@Param("subjectId") Long subjectId);

    /** Questions whose text or written answer mentions a keyword from a student's chat. */
    @Query("SELECT q FROM Question q WHERE q.active = true AND "
            + "(LOWER(q.questionText) LIKE LOWER(CONCAT('%', :term, '%')) "
            + "OR LOWER(q.correctText) LIKE LOWER(CONCAT('%', :term, '%')))")
    List<Question> searchByQuestionText(@Param("term") String term);
}
