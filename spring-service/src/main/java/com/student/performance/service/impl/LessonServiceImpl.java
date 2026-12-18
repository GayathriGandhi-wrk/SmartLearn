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
            log.info("AI lesson unavailable for topic {}; using built-in fallback content", topicId);
            return fallbackLesson(topicId, topic.getTopicName(), subjectName, difficulty, topic.getDescription());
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

    private LessonDto.LessonResponse fallbackLesson(Long topicId, String topicName, String subjectName,
                                                    String difficulty, String description) {
        String subject = (subjectName == null || subjectName.isBlank()) ? "this subject" : subjectName;
        String described = (description == null || description.isBlank()) ? "" : " " + description.trim();
        String levelNote = switch (difficulty == null ? "BEGINNER" : difficulty.toUpperCase(Locale.ROOT)) {
            case "INTERMEDIATE" -> "You should already know the basics; focus on how the pieces fit together.";
            case "ADVANCED" -> "Expect to reason about edge cases and trade-offs.";
            default -> "If you are new to it, take it one step at a time.";
        };

        List<LessonDto.Section> sections = List.of(
                new LessonDto.Section(
                        "What is " + topicName + "?",
                        topicName + " is a core idea in " + subject + "." + described
                                + " In simple terms, it is the part of the subject that deals with "
                                + topicName.toLowerCase(Locale.ROOT) + " and how it is applied in practice.",
                        "", ""),
                new LessonDto.Section(
                        "Why does " + topicName + " matter?",
                        "Later topics in " + subject + " build on " + topicName
                                + ", so getting comfortable with it now makes everything that follows easier. "
                                + "It also comes up in exams and in real problems.",
                        "", ""),
                new LessonDto.Section(
                        "Key points to remember",
                        "Learn the definition of " + topicName + " first, then the steps or rules that make it work. "
                                + "Keep the purpose in mind: knowing why a step is taken is what lets you apply it to a new problem "
                                + "instead of repeating an example.",
                        "", levelNote),
                new LessonDto.Section(
                        "A simple example",
                        "Start with the smallest example of " + topicName + " you can find. "
                                + "Work through it slowly, then change one thing and predict what happens. "
                                + "Comparing the two runs is the fastest way to see how " + topicName + " behaves.",
                        "", "Try the practice questions below to check your understanding."),
                new LessonDto.Section(
                        "Common mistakes",
                        "The most common mistakes are skipping the basics of " + topicName
                                + " to get to the interesting parts, and memorising steps without understanding why they are needed. "
                                + "Slow down on the definition and the first example before moving on.",
                        "", ""),
                new LessonDto.Section(
                        "Summary",
                        topicName + " is a foundational part of " + subject + ". Know what it is, why it matters and how to apply it "
                                + "to a simple example, then practise until the steps feel natural.",
                        "", "")
        );

        List<LessonDto.PracticeQuestion> questions = List.of(
                new LessonDto.PracticeQuestion(
                        "What is the main goal when learning " + topicName + "?",
                        "To memorise every detail without understanding it",
                        "To understand what it is and how to apply it",
                        "To skip the basics and go straight to advanced topics",
                        "To avoid practising examples",
                        "B",
                        "Understanding the idea and how to apply it is what makes the topic useful."),
                new LessonDto.PracticeQuestion(
                        "Which approach helps most when studying " + topicName + "?",
                        "Work through a small example and then try a variation",
                        "Read the definition once and move on",
                        "Only memorise the final answer",
                        "Skip practice questions",
                        "A",
                        "A small example and a variation show how the concept actually behaves."),
                new LessonDto.PracticeQuestion(
                        "Why is " + topicName + " important in " + subject + "?",
                        "It is unrelated to other topics",
                        "It only matters for one question type",
                        "It provides a foundation that later topics build on",
                        "It can be ignored after the first lesson",
                        "C",
                        "Foundational topics support the more advanced material that comes later.")
        );

        return new LessonDto.LessonResponse(
                topicId,
                topicName,
                subject,
                topicName + " - Tutorial",
                "A short, beginner-friendly introduction to " + topicName + " in " + subject + ".",
                sections,
                questions,
                "offline",
                false,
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
