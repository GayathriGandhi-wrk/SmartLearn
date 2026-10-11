package com.student.performance.service.impl;

import com.student.performance.dto.LessonDto;
import com.student.performance.entity.Topic;
import com.student.performance.exception.ResourceNotFoundException;
import com.student.performance.repository.TopicRepository;
import com.student.performance.service.AiServiceClient;
import com.student.performance.service.LessonService;
import com.student.performance.util.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Builds the W3Schools-style "Website" lesson shown in My Subjects.
 *
 * <p>The tutorial text and the practice questions are both written by the AI
 * service from the topic and its subject. This class only looks the topic up,
 * hands the AI service what it knows, and maps the reply onto the DTO the panel
 * renders. It never throws for a model that is simply unavailable: a lesson that
 * cannot be written is returned with an explanation, so the panel always has
 * something to show.
 */
@Service
public class LessonServiceImpl implements LessonService {

    private static final Logger log = LoggerFactory.getLogger(LessonServiceImpl.class);
    private static final int MAX_SECTIONS = 8;
    private static final int MAX_QUESTIONS = 8;
    /** Providers whose output is a real, model-written lesson. */
    private static final Set<String> AI_PROVIDERS = Set.of("gemini", "openai");

    private final TopicRepository topicRepository;
    private final AiServiceClient aiServiceClient;
    private final SecurityUtils securityUtils;

    public LessonServiceImpl(TopicRepository topicRepository,
                             AiServiceClient aiServiceClient,
                             SecurityUtils securityUtils) {
        this.topicRepository = topicRepository;
        this.aiServiceClient = aiServiceClient;
        this.securityUtils = securityUtils;
    }

    @Override
    @Transactional(readOnly = true)
    public LessonDto.LessonResponse lessonForTopic(Long topicId) {
        // Confirms the caller is a signed-in student before any work is done.
        securityUtils.getCurrentStudent();

        Topic topic = topicRepository.findById(topicId)
                .orElseThrow(() -> new ResourceNotFoundException("Topic not found: " + topicId));
        String subjectName = topic.getSubject() == null ? "" : topic.getSubject().getSubjectName();
        String difficulty = topic.getDifficultyLevel() == null ? "BEGINNER" : topic.getDifficultyLevel();

        Map<String, Object> response;
        try {
            response = aiServiceClient.generateLesson(
                    topic.getTopicName(), subjectName, difficulty, topic.getDescription());
        } catch (Exception ex) {
            log.warn("Lesson generation failed for topic {}: {}", topicId, ex.getMessage());
            response = null;
        }

        if (response == null || Boolean.FALSE.equals(response.get("available"))) {
            String message = text(response == null ? null : response.get("message"));
            if (message.isEmpty()) {
                message = "The lesson could not be generated right now. Please try again.";
            }
            return new LessonDto.LessonResponse(
                    topicId, topic.getTopicName(), subjectName,
                    topic.getTopicName() + " - Tutorial", "",
                    List.of(), List.of(), "unavailable", false, message);
        }

        List<LessonDto.Section> sections = sections(response.get("sections"));
        List<LessonDto.PracticeQuestion> questions = questions(response.get("questions"));
        String provider = text(response.get("provider"));
        String title = text(response.get("title"));
        if (title.isEmpty()) {
            title = topic.getTopicName() + " - Tutorial";
        }

        log.debug("Lesson for topic {} built with {} section(s) and {} question(s) (provider={})",
                topicId, sections.size(), questions.size(), provider);

        return new LessonDto.LessonResponse(
                topicId,
                topic.getTopicName(),
                subjectName,
                title,
                text(response.get("summary")),
                sections,
                questions,
                provider,
                AI_PROVIDERS.contains(provider.toLowerCase(Locale.ROOT)),
                null);
    }

    // ------------------------------------------------------------------ //
    @SuppressWarnings("unchecked")
    private List<LessonDto.Section> sections(Object value) {
        if (!(value instanceof List<?> rows)) {
            return List.of();
        }
        List<LessonDto.Section> sections = new ArrayList<>();
        for (Object row : rows) {
            if (sections.size() >= MAX_SECTIONS) {
                break;
            }
            if (!(row instanceof Map<?, ?> map)) {
                continue;
            }
            String heading = text(map.get("heading"));
            String body = text(map.get("body"));
            if (heading.isEmpty() || body.isEmpty()) {
                continue;
            }
            sections.add(new LessonDto.Section(
                    heading,
                    body,
                    text(map.get("code")),
                    text(map.get("note"))));
        }
        return sections;
    }

    @SuppressWarnings("unchecked")
    private List<LessonDto.PracticeQuestion> questions(Object value) {
        if (!(value instanceof List<?> rows)) {
            return List.of();
        }
        List<LessonDto.PracticeQuestion> questions = new ArrayList<>();
        for (Object row : rows) {
            if (questions.size() >= MAX_QUESTIONS) {
                break;
            }
            if (!(row instanceof Map<?, ?> map)) {
                continue;
            }
            String questionText = text(map.get("question_text"));
            String a = text(map.get("option_a"));
            String b = text(map.get("option_b"));
            String c = text(map.get("option_c"));
            String d = text(map.get("option_d"));
            String answer = text(map.get("correct_answer")).toUpperCase(Locale.ROOT);
            if (questionText.isEmpty() || a.isEmpty() || b.isEmpty() || c.isEmpty() || d.isEmpty()) {
                continue;
            }
            if (!List.of("A", "B", "C", "D").contains(answer)) {
                continue;
            }
            questions.add(new LessonDto.PracticeQuestion(
                    questionText, a, b, c, d, answer, text(map.get("explanation"))));
        }
        return questions;
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }
}
