package com.student.performance.dto;

import java.util.List;

public class LessonDto {

    /**
     * One part of a tutorial. {@code code} holds a short example snippet and is
     * empty when no code applies; {@code note} holds a tip or warning and is
     * empty when there is nothing to flag.
     */
    public record Section(
            String heading,
            String body,
            String code,
            String note
    ) {}

    /**
     * An inline practice question. The correct answer is included so the panel
     * can mark it the moment the student picks an option, W3Schools-style,
     * without a second round trip.
     */
    public record PracticeQuestion(
            String questionText,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            String correctAnswer,
            String explanation
    ) {}

    /**
     * @param provider   gemini, openai, template, or unavailable when the AI
     *                   service could not be reached at all
     * @param aiGenerated true when the lesson came from a model rather than the
     *                    offline templates
     */
    public record LessonResponse(
            Long topicId,
            String topicName,
            String subjectName,
            String title,
            String summary,
            List<Section> sections,
            List<PracticeQuestion> questions,
            String provider,
            boolean aiGenerated,
            String message
    ) {}
}
