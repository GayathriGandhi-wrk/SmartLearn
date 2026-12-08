package com.student.performance.service.impl;

import com.student.performance.dto.PredictionDto;
import com.student.performance.entity.ChatHistory;
import com.student.performance.entity.Prediction;
import com.student.performance.entity.Question;
import com.student.performance.entity.Student;
import com.student.performance.entity.Subject;
import com.student.performance.entity.Topic;
import com.student.performance.entity.WeakSubject;
import com.student.performance.exception.ResourceNotFoundException;
import com.student.performance.repository.ChatHistoryRepository;
import com.student.performance.repository.PredictionRepository;
import com.student.performance.repository.QuestionRepository;
import com.student.performance.repository.StudentRepository;
import com.student.performance.repository.SubjectRepository;
import com.student.performance.repository.TopicRepository;
import com.student.performance.repository.WeakSubjectRepository;
import com.student.performance.service.AiServiceClient;
import com.student.performance.service.ChatbotService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ChatbotServiceImpl implements ChatbotService {

    private static final Logger log = LoggerFactory.getLogger(ChatbotServiceImpl.class);
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "what", "why", "how", "when", "where", "which",
            "does", "about", "explain", "describe", "difference", "between", "compare",
            "tell", "from", "your", "this", "that", "have", "into", "they", "their");

    private static final Pattern WORD = Pattern.compile("[a-z][a-z0-9]{2,}");

    private final ChatHistoryRepository chatHistoryRepository;
    private final StudentRepository studentRepository;
    private final PredictionRepository predictionRepository;
    private final WeakSubjectRepository weakSubjectRepository;
    private final TopicRepository topicRepository;
    private final SubjectRepository subjectRepository;
    private final QuestionRepository questionRepository;
    private final AiServiceClient aiServiceClient;

    public ChatbotServiceImpl(ChatHistoryRepository chatHistoryRepository,
                              StudentRepository studentRepository,
                              PredictionRepository predictionRepository,
                              WeakSubjectRepository weakSubjectRepository,
                              TopicRepository topicRepository,
                              SubjectRepository subjectRepository,
                              QuestionRepository questionRepository,
                              AiServiceClient aiServiceClient) {
        this.chatHistoryRepository = chatHistoryRepository;
        this.studentRepository = studentRepository;
        this.predictionRepository = predictionRepository;
        this.weakSubjectRepository = weakSubjectRepository;
        this.topicRepository = topicRepository;
        this.subjectRepository = subjectRepository;
        this.questionRepository = questionRepository;
        this.aiServiceClient = aiServiceClient;
    }

    @Override
    @Transactional
    public PredictionDto.ChatbotResponse chat(Long studentId, String message, String provider,
                                              List<PredictionDto.ChatMessage> history) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));
        if (message == null || message.isBlank()) {
            message = "Explain the concept of binary search";
        }

        List<Map<String, String>> chatHistory = null;
        if (history != null && !history.isEmpty()) {
            chatHistory = history.stream()
                    .filter(h -> h.content() != null && h.role() != null)
                    .map(h -> Map.of("role", h.role(), "content", h.content()))
                    .toList();
        }

        Map<String, Object> context = buildContext(student);
        List<Map<String, Object>> syllabus = findRelevantSyllabus(message);
        if (!syllabus.isEmpty()) {
            context.put("topics", syllabus);
        }
        Map<String, Object> response = aiServiceClient.chat(message, provider, chatHistory, context);
        String reply;
        String intent = detectIntent(message);
        BigDecimal confidence = BigDecimal.valueOf(0.95);

        if (Boolean.FALSE.equals(response.get("available"))) {
            reply = localFallbackReply(message);
            confidence = BigDecimal.valueOf(0.85);
        } else if (response.get("reply") != null) {
            reply = response.get("reply").toString();
            if (response.get("confidence") != null) {
                try {
                    confidence = new BigDecimal(response.get("confidence").toString());
                } catch (NumberFormatException ignored) {
                }
            }
            if (response.get("intent") != null) {
                intent = response.get("intent").toString();
            }
        } else {
            reply = localFallbackReply(message);
            confidence = BigDecimal.valueOf(0.85);
        }

        ChatHistory chat = new ChatHistory();
        chat.setStudent(student);
        chat.setUserMessage(message);
        chat.setBotResponse(reply);
        chat.setIntent(intent);
        chat.setConfidence(confidence);
        chatHistoryRepository.save(chat);

        return new PredictionDto.ChatbotResponse(reply, intent, confidence, LocalDateTime.now());
    }

    public List<ChatHistory> getHistory(Long studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));
        return chatHistoryRepository.findTop50ByStudentOrderByCreatedAtDesc(student);
    }

    /**
     * Finds the syllabus topics the question is actually about. The question
     * bank is the source of truth here, so newly added departments (Medicine,
     * Media, Management, ...) are covered without changing the chatbot code.
     */
    private List<Map<String, Object>> findRelevantSyllabus(String message) {
        String lower = message == null ? "" : message.toLowerCase(Locale.ROOT);
        Set<String> words = words(lower);
        if (words.isEmpty()) {
            return List.of();
        }

        Map<Long, Topic> topics = new HashMap<>();
        Map<Long, Double> topicScores = new HashMap<>();
        if (lower.length() >= 8) {
            topicRepository.searchByNameOrDescription(lower).forEach(t -> topics.put(t.getTopicId(), t));
        }
        for (String word : words) {
            topicRepository.searchByNameOrDescription(word).forEach(t -> topics.put(t.getTopicId(), t));
        }
        topics.values().forEach(topic -> {
            String text = topic.getTopicName() + " " + (topic.getDescription() == null ? "" : topic.getDescription());
            double score = coverage(words, text);
            if (text.toLowerCase(Locale.ROOT).contains(lower)) {
                score += 1.0;
            }
            if (score >= 0.7) {
                topicScores.put(topic.getTopicId(), score);
            }
        });

        Map<Long, Question> questions = new HashMap<>();
        Map<Long, Double> questionScores = new HashMap<>();
        if (lower.length() >= 8) {
            questionRepository.searchByQuestionText(lower).forEach(q -> questions.put(q.getQuestionId(), q));
        }
        for (String word : words) {
            questionRepository.searchByQuestionText(word).forEach(q -> questions.put(q.getQuestionId(), q));
        }
        questions.values().forEach(question -> {
            String questionText = question.getQuestionText() == null ? "" : question.getQuestionText();
            String text = questionText + " "
                    + (question.getCorrectText() == null ? "" : question.getCorrectText()) + " "
                    + (question.getExplanation() == null ? "" : question.getExplanation());
            double score = coverage(words, text);
            if (questionText.toLowerCase(Locale.ROOT).contains(lower)) {
                score += 2.0;
            }
            if (score >= 0.75) {
                questionScores.put(question.getQuestionId(), score);
            }
        });

        List<Map<String, Object>> matches = new ArrayList<>();
        // An exact question from the question bank carries the stored answer,
        // but a comparison question must still describe both topics.
        boolean comparison = words.contains("difference") || words.contains("compare")
                || words.contains("versus") || words.contains("vs");
        if (!comparison) {
            questionScores.entrySet().stream()
                    .sorted(Comparator.comparingDouble((Map.Entry<Long, Double> e) -> e.getValue()).reversed())
                    .limit(2)
                    .forEach(entry -> {
                        Question question = questions.get(entry.getKey());
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("kind", "question");
                        item.put("question", question.getQuestionText());
                        item.put("answer", answerText(question));
                        item.put("explanation", question.getExplanation() == null ? "" : question.getExplanation());
                        item.put("topic", question.getTopic() == null ? "" : question.getTopic().getTopicName());
                        item.put("subject", question.getTopic() == null || question.getTopic().getSubject() == null
                                ? "" : question.getTopic().getSubject().getSubjectName());
                        item.put("difficulty", question.getDifficulty() == null ? "" : question.getDifficulty().name());
                        matches.add(item);
                    });
        }

        topicScores.entrySet().stream()
                .sorted(Comparator.comparingDouble((Map.Entry<Long, Double> e) -> e.getValue()).reversed())
                .limit(3)
                .forEach(entry -> {
                    Topic topic = topics.get(entry.getKey());
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("kind", "topic");
                    item.put("name", topic.getTopicName());
                    item.put("description", topic.getDescription() == null ? "" : topic.getDescription());
                    item.put("subject", topic.getSubject() == null ? "" : topic.getSubject().getSubjectName());
                    item.put("difficulty", topic.getDifficultyLevel());
                    item.put("hours", topic.getEstimatedHours());
                    matches.add(item);
                });

        if (matches.isEmpty()) {
            for (String word : words) {
                for (Subject subject : subjectRepository.searchByNameOrCode(word)) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("kind", "topic");
                    item.put("name", subject.getSubjectName());
                    item.put("description", subject.getDescription() == null ? "" : subject.getDescription());
                    item.put("subject", subject.getDepartment());
                    item.put("difficulty", "BEGINNER");
                    item.put("hours", subject.getCreditHours());
                    matches.add(item);
                    if (matches.size() == 3) {
                        break;
                    }
                }
                if (matches.size() == 3) {
                    break;
                }
            }
        }
        return matches;
    }

    private static Set<String> words(String text) {
        Set<String> result = new HashSet<>();
        Matcher matcher = WORD.matcher(text == null ? "" : text.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            String word = matcher.group();
            if (!STOP_WORDS.contains(word)) {
                result.add(word);
            }
        }
        return result;
    }

    private static double coverage(Set<String> messageWords, String candidateText) {
        Set<String> candidateWords = words(candidateText);
        long hits = messageWords.stream().filter(candidateWords::contains).count();
        return (double) hits / messageWords.size();
    }

    private static String answerText(Question question) {
        if (question.getCorrectText() != null && !question.getCorrectText().isBlank()) {
            return question.getCorrectText();
        }
        if (question.getCorrectAnswer() == null) {
            return "";
        }
        String option = switch (question.getCorrectAnswer()) {
            case A -> question.getOptionA();
            case B -> question.getOptionB();
            case C -> question.getOptionC();
            case D -> question.getOptionD();
        };
        return "Option " + question.getCorrectAnswer() + ": " + (option == null ? "" : option);
    }

    /**
     * Small, read-only snapshot of the student's performance. It lets the AI
     * tutor tailor its answer instead of giving the same reply to everyone.
     */
    private Map<String, Object> buildContext(Student student) {
        Map<String, Object> context = new HashMap<>();
        try {
            Prediction latest = predictionRepository
                    .findFirstByStudentOrderByCreatedAtDesc(student).orElse(null);
            if (latest != null) {
                putIfPresent(context, "predicted_grade", latest.getPredictedGrade());
                putIfPresent(context, "predicted_score", latest.getPredictedScore());
                putIfPresent(context, "risk_level", latest.getRiskLevel());
            }
        } catch (Exception ex) {
            log.debug("No prediction available for chatbot context: {}", ex.getMessage());
        }

        try {
            List<Map<String, Object>> weak = new ArrayList<>();
            for (WeakSubject item : weakSubjectRepository
                    .findByStudentOrderByWeaknessScoreDesc(student)) {
                Map<String, Object> entry = new HashMap<>();
                String name = item.getSubject() != null
                        ? item.getSubject().getSubjectName()
                        : item.getSubject().getSubjectCode();
                entry.put("subject", name);
                putIfPresent(entry, "accuracy", item.getAverageMarks());
                weak.add(entry);
                if (weak.size() == 5) {
                    break;
                }
            }
            if (!weak.isEmpty()) {
                context.put("weak_subjects", weak);
            }
        } catch (Exception ex) {
            log.debug("No weak subjects available for chatbot context: {}", ex.getMessage());
        }
        return context;
    }

    private static void putIfPresent(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private String detectIntent(String message) {
        String m = message.toLowerCase(Locale.ROOT);
        if (m.contains("concept") || m.contains("explain") || m.contains("what is") || m.contains("how does")) {
            return "CONCEPT_EXPLANATION";
        }
        if (m.contains("study") || m.contains("plan") || m.contains("schedule")) {
            return "STUDY_GUIDANCE";
        }
        if (m.contains("doubt") || m.contains("confused") || m.contains("not clear")) {
            return "DOUBT_SOLVING";
        }
        if (m.contains("predict") || m.contains("grade") || m.contains("score") || m.contains("risk")) {
            return "PERFORMANCE_INSIGHT";
        }
        return "GENERAL";
    }

    private String localFallbackReply(String message) {
        String m = message.toLowerCase(Locale.ROOT);
        if (m.contains("binary search")) {
            return "Binary search is an O(log n) algorithm that repeatedly divides a sorted array in half, comparing the target with the middle element to decide which half to search next.";
        }
        if (m.contains("study") || m.contains("plan")) {
            return "I recommend: 1) Revise your weakest topics first, 2) Attempt 15-20 practice questions daily, 3) Take one adaptive test every day, 4) Review your wrong answers before bed.";
        }
        if (m.contains("predict") || m.contains("grade")) {
            return "Go to the AI Prediction page to see your predicted grade and risk level. Focus on improving attendance and daily practice to boost your score.";
        }
        if (m.contains("hello") || m.contains("hi")) {
            return "Hello! I'm your AI study assistant. Ask me about concepts, study plans, doubts, or your performance predictions.";
        }
        return "That's a great question! For a detailed explanation, I'd suggest reviewing the related topic in the Subjects section and then practicing with the question bank. You can also ask me about specific concepts like 'binary search' or 'normalization'.";
    }
}
