package com.student.performance.service;

import com.student.performance.dto.LessonDto;

public interface LessonService {

    /**
     * W3Schools-style tutorial for a topic, with inline practice questions.
     *
     * <p>The lesson is written from the topic and its subject, so the "Website"
     * resource in My Subjects always opens useful content. When the AI service
     * cannot be reached the response still carries the topic and an explanation
     * instead of failing, so the panel has something to show.
     */
    LessonDto.LessonResponse lessonForTopic(Long topicId);
}
