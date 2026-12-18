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

    /**
     * Short answers for the concepts students ask about most. They are only
     * used when the question bank has no matching question, so the stored
     * syllabus answers always win when they exist.
     */
    private static final Map<String, String> CONCEPT_ANSWERS = new LinkedHashMap<>();

    static {
        CONCEPT_ANSWERS.put("binary search",
                "Binary search is an O(log n) algorithm that repeatedly divides a sorted array in half, "
                        + "comparing the target with the middle element to decide which half to search next.");
        CONCEPT_ANSWERS.put("mac address",
                "A MAC address (Media Access Control address) is the unique 48-bit hardware address of a "
                        + "network interface, written as six groups of hexadecimal digits such as "
                        + "00:1A:2B:3C:4D:5E. It is burned into the NIC, so it identifies a device on a local "
                        + "network; the Data Link layer uses it to label frames and switches use it to learn "
                        + "which port each device is on.");
        CONCEPT_ANSWERS.put("ip address",
                "An IP address identifies a device on a network. IPv4 is 32-bit (for example 192.168.1.1) "
                        + "and IPv6 is 128-bit. It addresses the logical host, while the MAC address addresses "
                        + "the physical interface.");
        CONCEPT_ANSWERS.put("osi model",
                "The OSI model has seven layers: Physical, Data Link, Network, Transport, Session, "
                        + "Presentation and Application. It describes how data moves between systems, from "
                        + "raw bits on the wire to the application.");
        CONCEPT_ANSWERS.put("normalization",
                "Normalization organizes database tables to reduce redundancy and dependency by splitting "
                        + "tables and defining relationships (1NF, 2NF, 3NF, BCNF).");
        CONCEPT_ANSWERS.put("primary key",
                "A primary key uniquely identifies each row in a table and cannot be null.");
        CONCEPT_ANSWERS.put("deadlock",
                "Deadlock happens when processes each hold a resource the other needs and none can proceed. "
                        + "The four conditions are mutual exclusion, hold-and-wait, no preemption and circular wait.");
        CONCEPT_ANSWERS.put("big o",
                "Big-O notation describes how an algorithm's time or space grows with input size, "
                        + "for example O(1) constant, O(log n) logarithmic, O(n) linear and O(n^2) quadratic.");
    }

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
            reply = localFallbackReply(message, syllabus);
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
            reply = localFallbackReply(message, syllabus);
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
        // A student asking "explain ..." wants a definition, so definitional
        // questions from the bank are ranked above ones that only test a detail.
        boolean wantsDefinition = lower.contains("explain") || lower.contains("what is")
                || lower.contains("what does") || lower.contains("define")
                || lower.contains("how does") || lower.contains("how do");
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
            double base = coverage(words, text);
            if (questionText.toLowerCase(Locale.ROOT).contains(lower)) {
                base += 2.0;
            }
            if (base < 0.75) {
                return;
            }
            // Ranking only: a question that uses the student's own words in its
            // text beats one that mentions them solely in its explanation.
            double rank = coverage(words, questionText);
            if (wantsDefinition) {
                String qt = questionText.toLowerCase(Locale.ROOT);
                if (qt.startsWith("what is") || qt.startsWith("what does")
                        || qt.contains("stand for") || qt.contains("define")) {
                    rank += 0.5;
                }
            }
            questionScores.put(question.getQuestionId(), base + rank);
        });

        List<Map<String, Object>> matches = new ArrayList<>();
        // An exact question from the question bank carries the stored answer,
        // but a comparison question must still describe both topics.
        boolean comparison = words.contains("difference") || words.contains("compare")
                || words.contains("versus") || words.contains("vs");
        if (!comparison) {
            questionScores.entrySet().stream()
                    .sorted(Comparator.comparingDouble((Map.Entry<Long, Double> e) -> e.getValue()).reversed()
                            .thenComparing((Map.Entry<Long, Double> e) -> e.getKey()))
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
                .sorted(Comparator.comparingDouble((Map.Entry<Long, Double> e) -> e.getValue()).reversed()
                        .thenComparing((Map.Entry<Long, Double> e) -> e.getKey()))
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

    /**
     * Reply used when the AI service cannot be reached. It answers from the
     * same syllabus matches that would have been handed to the model, so a
     * question such as "explain MAC address" still gets the stored question
     * bank answer instead of a canned "look in Subjects" message.
     */
    private String localFallbackReply(String message, List<Map<String, Object>> syllabus) {
        String m = message == null ? "" : message.toLowerCase(Locale.ROOT);
        if (m.isBlank()) {
            return "Please type a question and I'll help you with it.";
        }
        List<Map<String, Object>> matches = syllabus == null ? List.of() : syllabus;
        Set<String> words = words(m);

        // A greeting is a short message made of greeting words only. Matching
        // the substring "hi" would swallow "which" and "this".
        String[] tokens = m.trim().split("\\s+");
        boolean greeting = tokens.length <= 3 && (
                tokens[0].startsWith("hello") || tokens[0].startsWith("hey")
                        || tokens[0].startsWith("hi") || m.contains("good morning")
                        || m.contains("good evening") || m.contains("good afternoon"));
        if (greeting) {
            return "Hello! I'm your AI study assistant. Ask me about concepts, study plans, doubts, or your performance predictions.";
        }

        boolean comparison = words.contains("difference") || words.contains("compare")
                || words.contains("versus") || words.contains("vs");

        // An exact question from the question bank carries its stored answer,
        // but a comparison question must still describe both concepts.
        if (!comparison) {
            for (Map<String, Object> item : matches) {
                if (item.get("question") != null) {
                    return questionReply(item);
                }
            }
        }

        if (comparison) {
            List<String> parts = new ArrayList<>();
            for (Map.Entry<String, String> concept : CONCEPT_ANSWERS.entrySet()) {
                if (m.contains(concept.getKey())) {
                    parts.add(concept.getKey().toUpperCase(Locale.ROOT) + ": " + concept.getValue());
                    if (parts.size() == 2) {
                        break;
                    }
                }
            }
            for (Map<String, Object> item : matches) {
                if (parts.size() >= 2) {
                    break;
                }
                if (item.get("question") == null) {
                    String formatted = topicReply(item);
                    if (!formatted.isBlank() && !parts.contains(formatted)) {
                        parts.add(formatted);
                    }
                }
            }
            if (parts.size() >= 2) {
                return "Here is the comparison. " + String.join(" ", parts);
            }
        }

        for (Map.Entry<String, String> concept : CONCEPT_ANSWERS.entrySet()) {
            if (m.contains(concept.getKey())) {
                return concept.getValue();
            }
        }

        if (m.contains("study") || m.contains("plan") || m.contains("schedule")
                || m.contains("revision") || m.contains("revise")) {
            return "I recommend: 1) Revise your weakest topics first, 2) Attempt 15-20 practice questions daily, "
                    + "3) Take one adaptive test every day, 4) Review your wrong answers before bed.";
        }
        if (m.contains("predict") || m.contains("grade") || m.contains("score") || m.contains("risk")) {
            return "Go to the AI Prediction page to see your predicted grade and risk level. "
                    + "Focus on improving attendance and daily practice to boost your score.";
        }
        if (m.contains("doubt") || m.contains("confused") || m.contains("not clear") || m.contains("stuck")) {
            return "Let's clarify it step by step. Tell me the exact topic or question and I'll break it down for you.";
        }

        // Nothing curated matched: describe the syllabus topics the question is
        // about, so the student still gets real content from their own catalogue.
        List<String> topics = new ArrayList<>();
        for (Map<String, Object> item : matches) {
            if (topics.size() >= 2) {
                break;
            }
            if (item.get("question") == null) {
                String formatted = topicReply(item);
                if (!formatted.isBlank()) {
                    topics.add(formatted);
                }
            }
        }
        if (!topics.isEmpty()) {
            return String.join(" ", topics)
                    + " Open this topic in Subjects for a lesson, then try its practice questions.";
        }

        return "That's a great question! For a detailed explanation, I'd suggest reviewing the related topic in the Subjects section and then practicing with the question bank. You can also ask me about specific concepts like 'binary search' or 'normalization'.";
    }

    /** "Question: ... Answer: ... Why: ... Topic: ..." from a question-bank hit. */
    private static String questionReply(Map<String, Object> item) {
        StringBuilder sb = new StringBuilder("From your question bank - Question: ")
                .append(text(item.get("question"))).append(".");
        String answer = text(item.get("answer"));
        if (!answer.isBlank()) {
            sb.append(" Answer: ").append(answer).append(".");
        }
        String why = text(item.get("explanation"));
        if (!why.isBlank()) {
            sb.append(" Why: ").append(why.endsWith(".") ? why : why + ".");
        }
        String subject = text(item.get("subject"));
        String topic = text(item.get("topic"));
        if (!subject.isBlank() || !topic.isBlank()) {
            List<String> where = new ArrayList<>();
            if (!subject.isBlank()) {
                where.add(subject);
            }
            if (!topic.isBlank()) {
                where.add(topic);
            }
            sb.append(" Topic: ").append(String.join(" / ", where)).append(".");
        }
        return sb.toString();
    }

    /** "Name: description. It belongs to Subject." from a syllabus topic hit. */
    private static String topicReply(Map<String, Object> item) {
        String name = text(item.get("name"));
        String description = text(item.get("description"));
        StringBuilder sb = new StringBuilder();
        if (!name.isBlank()) {
            sb.append(name);
        }
        if (!description.isBlank()) {
            if (sb.length() > 0) {
                sb.append(": ");
            }
            sb.append(description.endsWith(".") ? description : description + ".");
        }
        String subject = text(item.get("subject"));
        if (!subject.isBlank() && !subject.equals(name)) {
            sb.append(" It belongs to ").append(subject).append(".");
        }
        return sb.toString().trim();
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }
}
