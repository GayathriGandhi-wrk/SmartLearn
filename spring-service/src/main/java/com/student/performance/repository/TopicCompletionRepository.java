package com.student.performance.repository;

import com.student.performance.entity.TopicCompletion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TopicCompletionRepository extends JpaRepository<TopicCompletion, Long> {

    Optional<TopicCompletion> findByStudent_StudentIdAndTopic_TopicId(Long studentId, Long topicId);

    /**
     * The topics this student has completed, with the time each one was marked.
     * Returns rows of {@code [topicId, completedAt]} so the subject topic list
     * can draw its badges without loading every completion entity.
     */
    @Query("""
            SELECT tc.topic.topicId, tc.completedAt
              FROM TopicCompletion tc
             WHERE tc.student.studentId = :studentId
            """)
    List<Object[]> findCompletedTopicRows(@Param("studentId") Long studentId);
}
