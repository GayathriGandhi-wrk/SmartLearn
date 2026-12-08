package com.student.performance.repository;

import com.student.performance.entity.QuestionServe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface QuestionServeRepository extends JpaRepository<QuestionServe, Long> {

    @Query("SELECT s.question.id FROM QuestionServe s WHERE s.student.id = :studentId")
    List<Long> findServedQuestionIds(@Param("studentId") Long studentId);
}
