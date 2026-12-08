package com.student.performance.repository;

import com.student.performance.entity.Subject;
import com.student.performance.entity.Topic;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TopicRepository extends JpaRepository<Topic, Long> {
    List<Topic> findBySubject(Subject subject);
    List<Topic> findBySubjectSubjectId(Long subjectId);
    List<Topic> findByDifficultyLevel(String difficultyLevel);

    /** Topics whose name or syllabus description mentions the student's keyword. */
    @Query("SELECT t FROM Topic t WHERE LOWER(t.topicName) LIKE LOWER(CONCAT('%', :term, '%')) "
            + "OR LOWER(t.description) LIKE LOWER(CONCAT('%', :term, '%'))")
    List<Topic> searchByNameOrDescription(@Param("term") String term);
}
