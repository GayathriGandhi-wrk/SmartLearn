package com.student.performance.service.impl;

import com.student.performance.dto.TopicResourceDto;
import com.student.performance.entity.Question;
import com.student.performance.entity.QuestionServe;
import com.student.performance.entity.ResourceView;
import com.student.performance.entity.Student;
import com.student.performance.entity.Test;
import com.student.performance.entity.TestQuestion;
import com.student.performance.entity.Topic;
import com.student.performance.exception.BadRequestException;
import com.student.performance.exception.ResourceNotFoundException;
import com.student.performance.repository.QuestionRepository;
import com.student.performance.repository.QuestionServeRepository;
import com.student.performance.repository.ResourceViewRepository;
import com.student.performance.repository.TestQuestionRepository;
import com.student.performance.repository.TestRepository;
import com.student.performance.repository.TopicRepository;
import com.student.performance.service.AiServiceClient;
import com.student.performance.service.QuestionService;
import com.student.performance.service.TopicResourceService;
import com.student.performance.util.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Tracks the tutorials a student opens and turns that into a quiz via the AI
 * service. Two rules govern the whole class.
 *
 * <p>The first is that a student is never shown the same question twice. That is
 * enforced two ways:
 *
 * <ul>
 *   <li>every question handed out gets a question_serves row, so anything
 *       already served to this student is excluded from the next batch;</li>
 *   <li>every question carries a SHA-256 of its normalised text, so a
 *       regenerated near-duplicate is rejected before it can enter the pool.</li>
 * </ul>
 *
 * <p>The second is that the questions must be about the lesson, not the subject.
 * A topic name is far too little to write a question from, so before generating
 * anything this class asks the AI service to read the resource itself - the
 * captions of a video up to the point the student had played, or the readable
 * text of a page - and hands that text to the model as the only permitted source
 * of facts. The extract is cached on the resource_views row so it is read once.
 * When nothing can be read (a video with no captions, a site that refuses
 * automated requests) the questions fall back to the topic and the response
 * carries the reason, so a generic test is never passed off as one taken from
 * the video.
 *
 * <p>The generated batch is then wrapped in a real {@code tests} row, so the
 * student takes it in the Adaptive Test module rather than in the topic panel
 * itself. That is deliberate: the test module already owns grading, the
 * countdown, XP and the test history, so the panel only has to hand the
 * questions over.
 *
 * <p>When the AI service cannot supply enough fresh questions (no API key, or the
 * topic bank is exhausted) the remaining slots are filled from the topic bank,
 * then from the rest of the subject's MCQ bank, and finally from a deterministic
 * offline generator. Every question in a learned test has four options and the
 * test always runs for the same amount of time, because the Adaptive Test screen
 * expects both.
 */
@Service
public class TopicResourceServiceImpl implements TopicResourceService {

    private static final Logger log = LoggerFactory.getLogger(TopicResourceServiceImpl.class);
    private static final int MAX_COUNT = 20;
    private static final int MAX_AI_ATTEMPTS = 3;
    /** The opening questions of a learned check are answered from a short clip. */
    private static final int VIDEO_QUESTION_COUNT = 5;
    /** A clip needs at least this much of the video to have been watched. */
    private static final int MIN_VIDEO_WATCHED_SECONDS = 30;
    /** Caption reads are slow, so only the most recently watched videos are used. */
    private static final int MAX_VIDEO_SOURCES = 3;
    /** Marks a test the student did not configure by hand, but earned by learning. */
    private static final String LEARNED_TEST_TYPE = "LEARNED";
    /** Every learned check is the same size and length, whatever the topic. */
    private static final int LEARNED_TEST_DURATION_MINUTES = 30;
    private static final int MIN_DURATION = 10;
    private static final int MAX_DURATION = 90;
    /** A resource is read once and reused, so the prompt is never left unbounded. */
    private static final int MAX_CONTENT_CHARS = 12000;
    /** Below this a "transcript" is a caption fragment, not a lesson. */
    private static final int MIN_CONTENT_CHARS = 200;
    /**
     * The documentation hosts the topic panel actually sends a student to.
     *
     * <p>Two things depend on this list. A URL outside it is not stored, so the
     * student gets no record of what they studied; and it is not fetched, so
     * there is no text to write the questions from. Anything a video or a page
     * has to be read from therefore has to be here, which is why it covers every
     * host {@code topic-resources.js} builds a link for rather than a handful of
     * favourites.
     *
     * <p>A host matches on its own name or as a subdomain of an entry, so
     * {@code docs.aws.amazon.com} and {@code en.wikipedia.org} are covered by
     * {@code aws.amazon.com} and {@code wikipedia.org} without opening the door
     * to the rest of those domains.
     */
    private static final Set<String> ALLOWED_HOSTS = Set.of(
            // Video
            "youtube.com", "youtu.be",
            // The general reference sites
            "w3schools.com", "developer.mozilla.org", "wikipedia.org", "google.com",
            "geeksforgeeks.org", "javatpoint.com", "tutorialspoint.com", "coursera.org",
            // Language documentation
            "docs.oracle.com", "dev.java", "learn.microsoft.com", "php.net", "python.org",
            "kotlinlang.org", "swift.org", "ruby-lang.org", "scala-lang.org",
            "cppreference.com", "cplusplus.com", "gnu.org", "nasm.us", "man7.org",
            "kernel.org", "typescriptlang.org", "javascript.info",
            // Web, backend and frontend frameworks
            "nodejs.org", "expressjs.com", "django-project.com", "djangoproject.com",
            "palletsprojects.com", "rubyonrails.org", "laravel.com", "spring.io",
            "react.dev", "vuejs.org", "angular.dev", "flutter.dev", "android.com",
            "bootstrap.com", "tailwindcss.com",
            // Data, databases and cloud
            "postgresql.org", "mysql.com", "mongodb.com", "redis.io", "sqlite.org",
            "apache.org", "aws.amazon.com", "cloud.google.com", "azure.microsoft.com",
            "docker.com", "kubernetes.io", "helm.sh", "terraform.io",
            // Data science, ML and AI
            "numpy.org", "scipy.org", "pandas.pydata.org",
            "matplotlib.org", "scikit-learn.org", "pytorch.org", "tensorflow.org",
            "huggingface.co", "kaggle.com", "opencv.org",
            "developers.google.com", "spark.apache.org", "databricks.com",
            // Security
            "owasp.org", "mitre.org", "nvd.nist.gov",
            // Systems, networking and architecture
            "rfc-editor.org", "ietf.org", "w3.org",
            "riscv.org", "visualgo.net", "craftinginterpreters.com",
            "dataintensive.net", "roadmap.sh", "git-scm.com", "github.com",
            // Engineering practice
            "ieee.org", "acm.org", "iso.org", "nist.gov",
            // University and reference material
            "cmu.edu", "wisc.edu", "mit.edu", "stanford.edu", "berkeley.edu",
            "ocw.mit.edu", "15445.courses.cs.cmu.edu", "pages.cs.wisc.edu",
            // Other subjects
            "khanacademy.org", "allaboutcircuits.com", "investopedia.com",
            "accountingcoach.com", "marketingexamples.com", "toastmasters.org",
            "digitalforensicsmagazine.com", "linuxjourney.com", "wooledge.org",
            "programiz.com", "nptel.ac.in", "nvlpubs.nist.gov",
            "r-project.org", "ethereum.org", "isocpp.org", "learnopengl.com", "web.dev");

    /** One offline multiple-choice question: the prompt, the right answer and three distractors. */
    private record OfflineMcq(String question, String correct,
                              String wrong1, String wrong2, String wrong3) {}

    /**
     * Deterministic MCQs used only when the AI service is unreachable and the
     * seeded banks cannot fill a learned test on their own. They test how the
     * concept is learned and applied rather than inventing facts about it, so
     * they stay honest for every topic. The templates mention the topic name, so
     * two topics never share a content hash.
     */
    private static final List<OfflineMcq> OFFLINE_MCQS = List.of(
            new OfflineMcq(
                    "Which statement best describes {topic}?",
                    "{topic} is a core concept in {subject} that students must understand to work with it effectively.",
                    "{topic} is an unrelated topic with no connection to {subject}.",
                    "{topic} is only used in industries outside {subject}.",
                    "{topic} has no effect on how {subject} systems behave."),
            new OfflineMcq(
                    "In {subject}, what is the primary purpose of {topic}?",
                    "To provide the techniques and principles needed to solve problems in {subject}.",
                    "To increase the hardware cost of a {subject} project.",
                    "To replace the need for testing in {subject}.",
                    "To reduce the number of topics studied in {subject}."),
            new OfflineMcq(
                    "Which skill is most useful when applying {topic}?",
                    "Breaking the problem down and reasoning about it step by step.",
                    "Memorising definitions without practising them.",
                    "Avoiding all written work.",
                    "Skipping verification of results."),
            new OfflineMcq(
                    "A student is stuck on a problem involving {topic}. What should they do first?",
                    "Review the definitions and work through a simple example of {topic}.",
                    "Skip the topic and revise an unrelated chapter.",
                    "Copy an answer without understanding it.",
                    "Give up on the problem permanently."),
            new OfflineMcq(
                    "Which statement about {topic} is TRUE?",
                    "{topic} builds on the fundamental ideas of {subject} and extends them to practical problems.",
                    "{topic} contradicts every other topic in {subject}.",
                    "{topic} is only relevant to theoretical research.",
                    "{topic} has no connection to {subject} at all."),
            new OfflineMcq(
                    "How deeply should a student master {topic}?",
                    "Enough to explain the concept and apply it to unfamiliar problems.",
                    "Memorising the wording of the definition only.",
                    "Only knowing the name of the concept.",
                    "No study at all, since it is never examined."),
            new OfflineMcq(
                    "Which of the following is the best way to verify your understanding of {topic}?",
                    "Solve practice problems on {topic} and review the explanations for mistakes.",
                    "Reading the heading once and moving on.",
                    "Assuming the topic is clear because it sounds familiar.",
                    "Waiting for an exam to find out what was missed."),
            new OfflineMcq(
                    "In an exam, a question on {topic} is likely to test:",
                    "Your ability to apply the concept of {topic} to a new situation.",
                    "How quickly you can write without reading the question.",
                    "How many unrelated topics you have memorised.",
                    "Whether you skipped the topic entirely."),
            new OfflineMcq(
                    "Why is {topic} taught as part of {subject}?",
                    "Later topics and real problems in {subject} are built on it, so it cannot be skipped.",
                    "It is only included to fill the syllabus length.",
                    "It is unrelated to any practical work in {subject}.",
                    "It is easier than every other topic in {subject}."),
            new OfflineMcq(
                    "A classmate explains {topic} in their own words. What shows real understanding?",
                    "They can explain the idea clearly and then apply it to a problem that was not in the notes.",
                    "They repeat the definition word for word and stop there.",
                    "They use the longest words they can find.",
                    "They say the topic is easy without giving a reason."),
            new OfflineMcq(
                    "Which of these is a realistic use of {topic} in industry?",
                    "Solving a real constraint in a {subject} system where the standard approach is insufficient.",
                    "Avoiding all engineering work in {subject}.",
                    "Replacing every design decision with guesswork.",
                    "Declining to test the solution before shipping it."),
            new OfflineMcq(
                    "What is the most common mistake students make with {topic}?",
                    "Memorising the steps without understanding why each step is needed.",
                    "Writing the answer in readable handwriting.",
                    "Checking the result against the expected outcome.",
                    "Asking for help when a step is unclear."),
            new OfflineMcq(
                    "How would you revise {topic} the night before a test?",
                    "Work through several varied problems on {topic} and note where you needed the notes.",
                    "Read the chapter once and stop.",
                    "Study a completely different topic instead.",
                    "Only revise the parts you already know well."),
            new OfflineMcq(
                    "A practical problem needs {topic}. What must you identify first?",
                    "The goal of the problem, so you can decide which parts of {topic} are actually needed.",
                    "The shortest possible answer, before understanding the problem.",
                    "The code style to use, ignoring the goal.",
                    "Whether someone else has already solved it."),
            new OfflineMcq(
                    "Which statement shows a student has moved past basic {topic} knowledge?",
                    "They can adapt {topic} to a problem that is not a direct copy of an example.",
                    "They can recite the definition of {topic} word for word.",
                    "They have completed only the introduction page.",
                    "They avoid using {topic} in any exercise."),
            new OfflineMcq(
                    "What is the best first step when learning {topic}?",
                    "Understand the key terms and how they connect to the rest of {subject}.",
                    "Memorise the chapter title and stop.",
                    "Start with the hardest exam paper immediately.",
                    "Ignore the definitions and guess the meaning."),
            new OfflineMcq(
                    "When you get a {topic} question wrong, what is the most useful next step?",
                    "Review the explanation and try a similar problem until the reasoning is clear.",
                    "Move on and never look at the topic again.",
                    "Change the answer without checking why it was wrong.",
                    "Memorise the letter of the correct option only."),
            new OfflineMcq(
                    "How does {topic} connect to the rest of {subject}?",
                    "It provides ideas that later topics and practical problems build on.",
                    "It is completely separate from every other topic.",
                    "It replaces the need to study the rest of {subject}.",
                    "It only matters after the course is finished."),
            new OfflineMcq(
                    "Which habit best prepares you for a test on {topic}?",
                    "Spacing practice over several days and checking each answer against the concept.",
                    "Cramming the night before and skipping all practice.",
                    "Reading the notes once without testing yourself.",
                    "Only revising the easiest examples."),
            new OfflineMcq(
                    "What does it mean to understand {topic} rather than just memorise it?",
                    "You can explain it in your own words and apply it to a new problem.",
                    "You can repeat the definition without knowing what it means.",
                    "You can recognise the topic name in a list.",
                    "You can copy the worked example exactly.")
    );

    private final ResourceViewRepository resourceViewRepository;
    private final QuestionRepository questionRepository;
    private final QuestionServeRepository questionServeRepository;
    private final TopicRepository topicRepository;
    private final TestRepository testRepository;
    private final TestQuestionRepository testQuestionRepository;
    private final AiServiceClient aiServiceClient;
    private final QuestionService questionService;
    private final SecurityUtils securityUtils;

    public TopicResourceServiceImpl(ResourceViewRepository resourceViewRepository,
                                    QuestionRepository questionRepository,
                                    QuestionServeRepository questionServeRepository,
                                    TopicRepository topicRepository,
                                    TestRepository testRepository,
                                    TestQuestionRepository testQuestionRepository,
                                    AiServiceClient aiServiceClient,
                                    QuestionService questionService,
                                    SecurityUtils securityUtils) {
        this.resourceViewRepository = resourceViewRepository;
        this.questionRepository = questionRepository;
        this.questionServeRepository = questionServeRepository;
        this.topicRepository = topicRepository;
        this.testRepository = testRepository;
        this.testQuestionRepository = testQuestionRepository;
        this.aiServiceClient = aiServiceClient;
        this.questionService = questionService;
        this.securityUtils = securityUtils;
    }

    // ------------------------------------------------------------------ //
    // Resource views
    // ------------------------------------------------------------------ //
    @Override
    @Transactional
    public TopicResourceDto.ViewResponse recordView(Long topicId, TopicResourceDto.ViewRequest request) {
        if (request == null || request.resourceTitle() == null || request.resourceTitle().isBlank()) {
            throw new BadRequestException("resourceTitle is required");
        }
        Student student = securityUtils.getCurrentStudent();
        Topic topic = requireTopic(topicId);

        String url = truncate(sanitiseUrl(request.resourceUrl()), 500);
        ResourceView.ResourceType type = parseType(request.resourceType());
        String title = truncate(request.resourceTitle().trim(), 255);
        String key = hash(student.getStudentId() + "|" + topicId + "|" + url);

        if (resourceViewRepository.touch(key, LocalDateTime.now()) > 0) {
            return resourceViewRepository.findByResourceKey(key)
                    .map(TopicResourceDto::toViewResponse)
                    .orElseThrow(() -> new ResourceNotFoundException("Resource view not found"));
        }

        ResourceView view = new ResourceView();
        view.setStudent(student);
        view.setTopic(topic);
        view.setResourceType(type);
        view.setResourceTitle(title);
        view.setResourceUrl(url);
        view.setResourceKey(key);
        try {
            return TopicResourceDto.toViewResponse(resourceViewRepository.save(view));
        } catch (DataIntegrityViolationException ex) {
            // Two clicks on the same link raced; the first one already stored it.
            return resourceViewRepository.findByResourceKey(key)
                    .map(TopicResourceDto::toViewResponse)
                    .orElseThrow(() -> new ResourceNotFoundException("Resource view not found"));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<TopicResourceDto.ViewResponse> listViews(Long topicId) {
        Student student = securityUtils.getCurrentStudent();
        Topic topic = requireTopic(topicId);
        return resourceViewRepository.findByStudentAndTopicOrderByLastViewedAtDesc(student, topic)
                .stream()
                .map(TopicResourceDto::toViewResponse)
                .toList();
    }

    @Override
    @Transactional
    public TopicResourceDto.ViewResponse recordProgress(Long topicId, Long viewId,
                                                       TopicResourceDto.ProgressRequest request) {
        Student student = securityUtils.getCurrentStudent();
        requireTopic(topicId);
        ResourceView view = resourceViewRepository.findById(viewId)
                .filter(v -> student.getStudentId().equals(v.getStudent().getStudentId()))
                .orElseThrow(() -> new ResourceNotFoundException("Resource view not found: " + viewId));

        Integer duration = positive(request == null ? null : request.durationSeconds());
        Integer watched = clampToDuration(positive(request == null ? null : request.watchedSeconds()), duration);
        if (watched == null) {
            throw new BadRequestException("watchedSeconds must be a positive number of seconds");
        }

        boolean changed = false;
        if (duration != null && !duration.equals(view.getDurationSeconds())) {
            view.setDurationSeconds(duration);
            changed = true;
        }
        // Only ever moves forward. A student who rewinds to rewatch a hard
        // section has not unlearnt the rest, and shrinking the mark here would
        // quietly shrink the test they are about to be given.
        if (view.getWatchedSeconds() == null || watched > view.getWatchedSeconds()) {
            view.setWatchedSeconds(watched);
            changed = true;
        }
        String label = progressLabel(view.getWatchedSeconds(), view.getDurationSeconds());
        if (!label.equals(view.getProgressLabel())) {
            view.setProgressLabel(label);
            changed = true;
        }
        if (!changed) {
            return TopicResourceDto.toViewResponse(view);
        }
        return TopicResourceDto.toViewResponse(resourceViewRepository.save(view));
    }

    // ------------------------------------------------------------------ //
    // Concepts waiting to be tested
    // ------------------------------------------------------------------ //
    @Override
    @Transactional(readOnly = true)
    public List<TopicResourceDto.PendingTest> listPendingTests() {
        Student student = securityUtils.getCurrentStudent();
        Set<Long> tested = new HashSet<>(testQuestionRepository.findTestedTopicIds(student.getStudentId()));

        List<TopicResourceDto.PendingTest> pending = new ArrayList<>();
        for (Object[] row : resourceViewRepository.summariseStudiedTopics(student.getStudentId())) {
            Long topicId = (Long) row[0];
            if (topicId == null || tested.contains(topicId)) {
                continue;
            }
            Topic topic = topicRepository.findById(topicId).orElse(null);
            if (topic == null) {
                continue;
            }
            int resourceCount = row[1] == null ? 0 : ((Number) row[1]).intValue();
            pending.add(new TopicResourceDto.PendingTest(
                    topicId,
                    topic.getTopicName(),
                    topic.getSubject() == null ? "" : topic.getSubject().getSubjectName(),
                    topic.getDifficultyLevel(),
                    conceptQuestionCount(topic),
                    LEARNED_TEST_DURATION_MINUTES,
                    resourceCount,
                    String.valueOf(row[2])));
        }
        return pending;
    }

    // ------------------------------------------------------------------ //
    // Generation
    // ------------------------------------------------------------------ //
    @Override
    @Transactional
    public TopicResourceDto.GenerateResponse generate(Long topicId, TopicResourceDto.GenerateRequest request) {
        Student student = securityUtils.getCurrentStudent();
        Topic topic = requireTopic(topicId);
        TopicResourceDto.GenerateRequest req = request == null
                ? new TopicResourceDto.GenerateRequest(null, null, null, null, null)
                : request;

        int count = req.count() == null ? conceptQuestionCount(topic) : req.count();
        count = clamp(count, 1, MAX_COUNT);
        // Fall back to the topic's own level, then BEGINNER, so a request without
        // an explicit difficulty can never produce a null.
        Question.Difficulty difficulty = parseDifficulty(req.difficulty());
        if (difficulty == null) {
            difficulty = parseDifficulty(topic.getDifficultyLevel());
        }
        if (difficulty == null) {
            difficulty = Question.Difficulty.BEGINNER;
        }

        // Everything this student has already been served in this topic.
        List<String> servedTexts = new ArrayList<>(
                questionRepository.findServedTextsForStudent(student.getStudentId(), topicId));
        Set<String> blocked = new HashSet<>();
        servedTexts.forEach(text -> blocked.add(normalise(text)));
        Set<Long> servedIds = new HashSet<>(questionServeRepository.findServedQuestionIds(student.getStudentId()));

        ResourceView view = resolveView(student, topic, req.resourceViewId());
        String resourceTitle = view == null ? "" : view.getResourceTitle();
        String subjectName = topic.getSubject() == null ? "" : topic.getSubject().getSubjectName();
        // What the resource actually said, up to the point the student reached.
        // This is what the questions get written from; the topic description is
        // only the fallback for when a video has no captions or a site refuses
        // to be read.
        ResourceContent content = resolveContent(view);
        // The topic description is the closest thing we have to a statement of
        // the concept, so it is what the model is told to test.
        String concept = conceptFor(topic, resourceTitle);

        List<Question> served = new ArrayList<>();
        Set<Long> pickedIds = new HashSet<>();

        // Existing questions in this topic, so we never duplicate a seeded one.
        List<Question> topicQuestions = questionRepository.findByTopicActive(topicId);
        Set<String> topicTexts = new HashSet<>();
        for (Question existing : topicQuestions) {
            topicTexts.add(normalise(existing.getQuestionText()));
        }

        // 0) Video quests. The opening questions of a learned check are
        //    answered from a 30s/60s clip of a video this student has already
        //    watched in this topic. They are generated first so they keep the
        //    first slots, and the rest of the test is built around them.
        int videoTarget = Math.min(VIDEO_QUESTION_COUNT, count);
        if (videoTarget > 0) {
            List<ResourceView> videoViews = videoViewsFor(student, topic, view);
            if (!videoViews.isEmpty()) {
                List<Map<String, Object>> videos = new ArrayList<>();
                for (ResourceView videoView : videoViews) {
                    Map<String, Object> video = new HashMap<>();
                    video.put("url", videoView.getResourceUrl());
                    video.put("title", videoView.getResourceTitle());
                    video.put("watched_seconds", videoView.getWatchedSeconds());
                    videos.add(video);
                }
                Map<String, Object> videoResponse = aiServiceClient.generateVideoQuestions(
                        topic.getTopicName(), subjectName, difficulty.name(), videoTarget,
                        servedTexts, videos);
                for (Object row : rowsOf(videoResponse)) {
                    if (served.size() >= videoTarget) {
                        break;
                    }
                    Question q = toVideoQuestion(row, topic, difficulty, resourceTitle);
                    if (q == null || !isFourOptionMcq(q)) {
                        continue;
                    }
                    String normalised = normalise(q.getQuestionText());
                    if (blocked.contains(normalised) || topicTexts.contains(normalised)) {
                        continue;
                    }
                    // The same clip can be watched by every student in the
                    // topic, so its hash includes the student. The global
                    // existsByContentHash check would let the first student
                    // consume the question for everybody else.
                    q.setContentHash(hash(student.getStudentId() + "|video|"
                            + q.getVideoUrl() + "|" + q.getVideoStartSeconds() + "|"
                            + q.getQuestionText()));
                    Question saved = questionRepository.save(q);
                    topicTexts.add(normalised);
                    blocked.add(normalised);
                    served.add(saved);
                    pickedIds.add(saved.getQuestionId());
                    servedTexts.add(q.getQuestionText());
                }
            }
        }

        // 1) Ask the AI service. It sometimes echoes the avoid list back at us, so
        //    retry with the updated avoid list before giving up on the AI.
        Map<String, Object> response = null;
        for (int attempt = 0; attempt < MAX_AI_ATTEMPTS && served.size() < count; attempt++) {
            response = aiServiceClient.generateQuestions(
                    topic.getTopicName(), subjectName, resourceTitle,
                    difficulty.name(), count - served.size(), servedTexts, concept,
                    content.text());
            for (Object row : rowsOf(response)) {
                if (served.size() >= count) {
                    break;
                }
                Question q = toQuestion(row, topic, difficulty, resourceTitle);
                if (q == null || !isFourOptionMcq(q)) {
                    continue;
                }
                String normalised = normalise(q.getQuestionText());
                if (blocked.contains(normalised) || topicTexts.contains(normalised)) {
                    continue;
                }
                String hash = hash(q.getQuestionText());
                if (questionRepository.existsByContentHash(hash)) {
                    continue;
                }
                q.setContentHash(hash);
                Question saved = questionRepository.save(q);
                topicTexts.add(normalised);
                served.add(saved);
                pickedIds.add(saved.getQuestionId());
                // Feed it back so a retry cannot return the same text.
                servedTexts.add(q.getQuestionText());
            }
        }

        // The AI client reports an unreachable service as available=false, and
        // the template provider means no model was reachable either. In both
        // cases the offline generator can finish the batch with questions about
        // this topic. A real model that merely ran out of fresh questions is not
        // padded with templates, so a genuinely exhausted topic still comes back
        // empty rather than being filled with generic filler.
        String provider = response == null
                ? "unavailable"
                : String.valueOf(response.getOrDefault("provider", "unknown"));
        boolean aiUnavailable = response == null
                || Boolean.FALSE.equals(response.get("available"))
                || "unavailable".equalsIgnoreCase(provider);
        boolean useOffline = aiUnavailable || "template".equalsIgnoreCase(provider);

        // 2) Top up from the topic's own seeded bank.
        if (served.size() < count) {
            for (Question q : topicQuestions) {
                if (served.size() >= count) {
                    break;
                }
                if (!canUse(q, pickedIds, servedIds, blocked)) {
                    continue;
                }
                served.add(q);
                pickedIds.add(q.getQuestionId());
            }
        }

        // 3) Still short: write deterministic questions about this topic. This
        //    keeps a Photosynthesis test about Photosynthesis instead of borrowing
        //    Cell Membrane questions from the rest of the subject.
        if (useOffline && served.size() < count) {
            addOfflineQuestions(topic, subjectName, difficulty, resourceTitle, count,
                    served, pickedIds, topicTexts, blocked);
        }

        // 4) Last resort: a real model that could not fill the batch and an
        //    exhausted offline pool. The rest of the subject's MCQ bank is still
        //    better than handing the student an error or a three-question test.
        if (served.size() < count && topic.getSubject() != null) {
            for (Question q : questionRepository.findMcqBySubject(topic.getSubject().getSubjectId())) {
                if (served.size() >= count) {
                    break;
                }
                if (!canUse(q, pickedIds, servedIds, blocked)) {
                    continue;
                }
                served.add(q);
                pickedIds.add(q.getQuestionId());
            }
        }

        boolean fromBank = !served.isEmpty()
                && served.stream().noneMatch(q -> q.getSource() == Question.Source.AI);

        // 5) Mark everything as served so it is never offered to this student again.
        for (Question q : served) {
            if (!servedIds.contains(q.getQuestionId())) {
                questionServeRepository.save(newServe(student, q));
            }
        }

        log.debug("Generated {} question(s) for topic {} (provider={}, fromBank={}, content={})",
                served.size(), topicId, provider, fromBank,
                content.source() == null ? "none" : content.source().name());

        // 6) Hand the batch to the Adaptive Test module. The questions are
        //    already the ones the student "learned", so re-running the adaptive
        //    selector here would throw that away and ask about something else.
        boolean wantsTest = !Boolean.FALSE.equals(req.createTest());
        Test test = wantsTest && !served.isEmpty()
                ? createAdaptiveTest(student, topic, served, difficulty, resourceTitle, req.durationMinutes())
                : null;

        return new TopicResourceDto.GenerateResponse(
                topicId,
                topic.getTopicName(),
                subjectName,
                resourceTitle,
                provider,
                fromBank,
                count,
                served.stream().map(TopicResourceServiceImpl::toGenerated).toList(),
                test == null ? null : test.getTestId(),
                test == null ? null : test.getDurationMinutes(),
                content.source() == null ? null : content.source().name(),
                content.note(),
                content.coveredSeconds());
    }

    // ------------------------------------------------------------------ //
    // What the resource actually said
    // ------------------------------------------------------------------ //

    /**
     * Reads the text the student consumed: the captions of a video up to the
     * point they reached, or the readable text of a page.
     *
     * <p>A stored extract is only reused for the exact position it was read at,
     * so watching further is never answered from a stale short transcript. The
     * fetch is best effort - no captions, or a site that refuses automated
     * requests, simply means the questions fall back to the concept, and the
     * reason is passed back so the UI can say so rather than passing a generic
     * test off as one taken from the video.
     */
    private ResourceContent resolveContent(ResourceView view) {
        if (view == null) {
            return ResourceContent.none("No resource was recorded for this attempt.");
        }
        String url = view.getResourceUrl();
        if (url == null || url.isBlank()) {
            return ResourceContent.none("That resource had no usable link to read.");
        }

        // How much of a video counts as learned. Null means "all of it", which
        // is also what a page always means since a page has no position.
        Integer covered = view.getResourceType() == ResourceView.ResourceType.VIDEO
                ? view.getWatchedSeconds()
                : null;

        if (isReusable(view, covered)) {
            return new ResourceContent(view.getContentText(), view.getContentSource(),
                    covered, null);
        }

        Map<String, Object> response =
                aiServiceClient.extractContent(url, typeName(view), covered);
        if (response == null) {
            response = Map.of();
        }
        String text = truncate(text(response.get("text")), MAX_CONTENT_CHARS);
        if (text.length() < MIN_CONTENT_CHARS) {
            // A stub of a few words would only mislead the model, so it is
            // thrown away and the student is told why.
            return ResourceContent.none(fallbackNote(response));
        }

        view.setContentText(text);
        view.setContentSource(parseContentSource(text(response.get("source"))));
        // Recorded as the position that was asked for, not the one that came
        // back, so the same request reuses this extract and a different one
        // does not.
        view.setContentSeconds(covered);
        if (view.getDurationSeconds() == null) {
            view.setDurationSeconds(positive(asInt(response.get("duration_seconds"))));
        }
        resourceViewRepository.save(view);

        Integer actual = positive(asInt(response.get("covered_seconds")));
        return new ResourceContent(text, view.getContentSource(), actual, null);
    }

    /** True when the stored text was read for exactly the position being asked about. */
    private boolean isReusable(ResourceView view, Integer covered) {
        if (view.getContentText() == null || view.getContentText().isBlank()) {
            return false;
        }
        return Objects.equals(view.getContentSeconds(), covered);
    }

    /** The reason the AI service gave for having nothing, phrased for a student. */
    private String fallbackNote(Map<String, Object> response) {
        String message = text(response == null ? null : response.get("message"));
        return message.isEmpty()
                ? "The resource could not be read, so the questions cover the topic instead."
                : truncate(message, 200);
    }

    private String typeName(ResourceView view) {
        return view.getResourceType() == null ? null : view.getResourceType().name();
    }

    private ResourceView.ContentSource parseContentSource(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return ResourceView.ContentSource.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /**
     * The text of a resource, once it has been read.
     *
     * @param coveredSeconds the point in a video the text actually reaches, null
     *                       when it covers the whole resource
     * @param note           why there is no text, when there is none
     */
    private record ResourceContent(
            String text,
            ResourceView.ContentSource source,
            Integer coveredSeconds,
            String note) {

        static ResourceContent none(String note) {
            return new ResourceContent("", null, null, note);
        }
    }

    // ------------------------------------------------------------------ //
    // Concept scope
    // ------------------------------------------------------------------ //

    /**
     * Every learned check holds the same number of questions, so "Get started"
     * always builds a full-length test even for a topic with no seeded bank and
     * the AI service offline. Twenty is also the cap the adaptive selector uses.
     */
    static int conceptQuestionCount(Topic topic) {
        return MAX_COUNT;
    }

    /**
     * True when a question can go on the Adaptive Test screen: four distinct
     * options and a letter answer. Written bank questions have empty options, so
     * they are excluded rather than rendered as four blank buttons.
     */
    private static boolean isFourOptionMcq(Question q) {
        if (q == null || q.getCorrectAnswer() == null) {
            return false;
        }
        if (q.getQuestionType() != null && !"MCQ".equalsIgnoreCase(q.getQuestionType().trim())) {
            return false;
        }
        String a = q.getOptionA();
        String b = q.getOptionB();
        String c = q.getOptionC();
        String d = q.getOptionD();
        if (a == null || b == null || c == null || d == null
                || a.isBlank() || b.isBlank() || c.isBlank() || d.isBlank()) {
            return false;
        }
        return new HashSet<>(List.of(a.trim(), b.trim(), c.trim(), d.trim())).size() == 4;
    }

    /** A bank question this batch may still use: right shape, unused and not blocked. */
    private static boolean canUse(Question q, Set<Long> pickedIds, Set<Long> servedIds,
                                  Set<String> blocked) {
        if (!isFourOptionMcq(q) || q.getQuestionId() == null || q.getVideoUrl() != null) {
            // A video question is only valid together with the clip it was
            // written from, which the video step supplies. Never pull one out
            // of the bank as an ordinary top-up.
            return false;
        }
        if (pickedIds.contains(q.getQuestionId()) || servedIds.contains(q.getQuestionId())) {
            return false;
        }
        return !blocked.contains(normalise(q.getQuestionText()));
    }

    /** Fills the remaining slots with deterministic offline MCQs. */
    private void addOfflineQuestions(Topic topic, String subjectName, Question.Difficulty difficulty,
                                     String resourceTitle, int count, List<Question> served,
                                     Set<Long> pickedIds, Set<String> topicTexts, Set<String> blocked) {
        String topicName = topic.getTopicName() == null || topic.getTopicName().isBlank()
                ? "this topic" : topic.getTopicName().trim();
        String subject = subjectName == null || subjectName.isBlank() ? "this subject" : subjectName;
        int index = 0;
        for (OfflineMcq template : OFFLINE_MCQS) {
            if (served.size() >= count) {
                break;
            }
            String questionText = fillTemplate(template.question(), topicName, subject);
            String normalised = normalise(questionText);
            if (blocked.contains(normalised) || topicTexts.contains(normalised)
                    || questionRepository.existsByContentHash(hash(questionText))) {
                index++;
                continue;
            }
            Question q = offlineQuestion(template, index, topic, difficulty, resourceTitle,
                    topicName, subject);
            q.setContentHash(hash(questionText));
            Question saved = questionRepository.save(q);
            served.add(saved);
            pickedIds.add(saved.getQuestionId());
            topicTexts.add(normalised);
            blocked.add(normalised);
            index++;
        }
    }

    /** Builds one offline MCQ, rotating which option holds the correct answer. */
    private Question offlineQuestion(OfflineMcq template, int index, Topic topic,
                                     Question.Difficulty difficulty, String resourceTitle,
                                     String topicName, String subjectName) {
        List<String> options = new ArrayList<>(4);
        options.add(fillTemplate(template.correct(), topicName, subjectName));
        options.add(fillTemplate(template.wrong1(), topicName, subjectName));
        options.add(fillTemplate(template.wrong2(), topicName, subjectName));
        options.add(fillTemplate(template.wrong3(), topicName, subjectName));
        int correctIndex = Math.floorMod(index, 4);
        String displaced = options.set(correctIndex, options.get(0));
        options.set(0, displaced);

        Question q = new Question();
        q.setTopic(topic);
        q.setQuestionText(truncate(fillTemplate(template.question(), topicName, subjectName), 2000));
        q.setOptionA(truncate(options.get(0), 500));
        q.setOptionB(truncate(options.get(1), 500));
        q.setOptionC(truncate(options.get(2), 500));
        q.setOptionD(truncate(options.get(3), 500));
        q.setCorrectAnswer(Question.Answer.values()[correctIndex]);
        q.setExplanation(truncate("The correct answer is: " + options.get(correctIndex)
                + " Check why the other options are wrong before moving on.", 2000));
        q.setDifficulty(difficulty);
        q.setMarks(marksFor(difficulty));
        q.setQuestionType("MCQ");
        q.setActive(true);
        q.setSource(Question.Source.AI);
        q.setSourceResource(truncate(resourceTitle == null ? "" : resourceTitle, 255));
        return q;
    }

    private static String fillTemplate(String template, String topic, String subject) {
        return template.replace("{topic}", topic).replace("{subject}", subject);
    }

    /**
     * What the questions should be about. The topic name always anchors it, the
     * description says what the concept covers, and the resource the student
     * actually worked through narrows it further. Never empty for a real topic,
     * because an unnamed concept is what lets the model drift.
     */
    private String conceptFor(Topic topic, String resourceTitle) {
        String name = topic == null || topic.getTopicName() == null ? "" : topic.getTopicName().trim();
        String description = topic == null || topic.getDescription() == null
                ? "" : topic.getDescription().trim();

        StringBuilder concept = new StringBuilder(name);
        if (!description.isEmpty()) {
            concept.append(": ").append(description);
        }
        if (resourceTitle != null && !resourceTitle.isBlank()) {
            concept.append(" (from the resource: ").append(resourceTitle.trim()).append(")");
        }
        return truncate(concept.toString(), 500);
    }

    // ------------------------------------------------------------------ //
    // Adaptive test hand-off
    // ------------------------------------------------------------------ //

    /**
     * Wraps the freshly generated questions in a real test row so the student
     * takes them in the Adaptive Test module: countdown, navigation, grading,
     * XP and a row in the test history, all for free.
     *
     * <p>Any test still in progress is cancelled first. That mirrors
     * {@code TestServiceImpl.startTest} and is what keeps
     * {@code GET /tests/active} unambiguous - the resume button on the test
     * page must always point at the test the student just generated, never at
     * one they abandoned earlier.
     */
    private Test createAdaptiveTest(Student student, Topic topic, List<Question> questions,
                                    Question.Difficulty difficulty, String resourceTitle,
                                    Integer requestedDuration) {
        for (Test open : testRepository.findByStudentAndStatus(student, Test.Status.IN_PROGRESS)) {
            open.setStatus(Test.Status.CANCELLED);
            testRepository.save(open);
        }

        int duration = requestedDuration == null
                ? LEARNED_TEST_DURATION_MINUTES
                : clamp(requestedDuration, MIN_DURATION, MAX_DURATION);

        Test test = new Test();
        test.setStudent(student);
        // LEARNED keeps it distinguishable from a test the student configured
        // by hand, which is what the "based on what you learned" label keys off.
        test.setTestType(LEARNED_TEST_TYPE);
        test.setTitle(truncate(learnedTestTitle(topic, resourceTitle), 150));
        test.setDifficultyLevel(difficulty.name());
        test.setTotalQuestions(questions.size());
        test.setTotalMarks(questions.stream()
                .map(Question::getMarks)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        test.setDurationMinutes(duration);
        test.setStatus(Test.Status.IN_PROGRESS);
        test.setStartedAt(LocalDateTime.now());
        test = testRepository.save(test);

        int order = 1;
        for (Question q : questions) {
            TestQuestion tq = new TestQuestion();
            tq.setTest(test);
            tq.setQuestion(q);
            tq.setOrderNo(order++);
            tq.setAnswered(false);
            testQuestionRepository.save(tq);
        }

        log.debug("Created learned-check test {} with {} question(s) for topic {}",
                test.getTestId(), questions.size(), topic.getTopicId());
        return test;
    }

    /** Names the test after the topic, mentioning the resource when we know it. */
    private String learnedTestTitle(Topic topic, String resourceTitle) {
        String name = topic.getTopicName() == null ? "Topic" : topic.getTopicName().trim();
        if (resourceTitle == null || resourceTitle.isBlank()) {
            return "Learned check: " + name;
        }
        return "Learned check: " + name + " (" + resourceTitle.trim() + ")";
    }

    // ------------------------------------------------------------------ //
    // Answering
    // ------------------------------------------------------------------ //
    @Override
    @Transactional
    public TopicResourceDto.AnswerResponse answer(Long questionId, TopicResourceDto.AnswerRequest request) {
        if (request == null || request.selectedAnswer() == null) {
            throw new BadRequestException("selectedAnswer is required");
        }
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question not found: " + questionId));

        boolean correct = question.getCorrectAnswer() == request.selectedAnswer();
        // recordAttempt persists the attempt so it feeds the existing analytics too.
        questionService.recordAttempt(questionId, request.selectedAnswer(), null);

        return new TopicResourceDto.AnswerResponse(
                questionId,
                question.getCorrectAnswer().name(),
                question.getExplanation(),
                correct);
    }

    // ------------------------------------------------------------------ //
    // Helpers
    // ------------------------------------------------------------------ //
    private Topic requireTopic(Long topicId) {
        return topicRepository.findById(topicId)
                .orElseThrow(() -> new ResourceNotFoundException("Topic not found: " + topicId));
    }

    private ResourceView resolveView(Student student, Topic topic, Long viewId) {
        if (viewId != null) {
            return resourceViewRepository.findById(viewId)
                    .filter(v -> student.getStudentId().equals(v.getStudent().getStudentId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Resource view not found: " + viewId));
        }
        List<ResourceView> recent =
                resourceViewRepository.findByStudentAndTopicOrderByLastViewedAtDesc(student, topic);
        return recent.isEmpty() ? null : recent.get(0);
    }

    private QuestionServe newServe(Student student, Question question) {
        QuestionServe serve = new QuestionServe();
        serve.setStudent(student);
        serve.setQuestion(question);
        return serve;
    }

    @SuppressWarnings("unchecked")
    private List<Object> rowsOf(Map<String, Object> response) {
        if (response == null) {
            return List.of();
        }
        Object questions = response.get("questions");
        return questions instanceof List ? (List<Object>) questions : List.of();
    }

    /** Validates the model output and maps it onto our entity. Returns null when unusable. */
    private Question toQuestion(Object row, Topic topic, Question.Difficulty fallbackDifficulty,
                                String resourceTitle) {
        if (!(row instanceof Map<?, ?> map)) {
            return null;
        }
        String text = text(map.get("question_text"));
        Question.Difficulty difficulty = parseDifficulty(text(map.get("difficulty")));
        Question.Difficulty effective = difficulty == null ? fallbackDifficulty : difficulty;

        String rawType = text(map.get("question_type"));
        if (rawType.isEmpty()) {
            rawType = text(map.get("type"));
        }
        String type = rawType.isEmpty() ? "MCQ"
                : rawType.toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');

        // Written questions: a fill-in-the-blank or a short-answer question has no
        // options and is graded against the model answer in correct_text.
        if (!"MCQ".equals(type)) {
            String correctText = text(map.get("correct_text"));
            if (correctText.isEmpty()) {
                // Some models put the written answer under correct_answer.
                correctText = text(map.get("correct_answer"));
            }
            if (text.isEmpty() || correctText.isEmpty()) {
                return null;
            }
            String normalisedType = ("FILL_BLANK".equals(type) || "FILL_IN_THE_BLANK".equals(type)
                    || "FILL".equals(type)) ? "FILL_BLANK" : "SHORT_ANSWER";

            Question q = new Question();
            q.setTopic(topic);
            q.setQuestionText(truncate(text, 2000));
            // The option columns are NOT NULL, so written questions store empty
            // strings and the correct_answer enum is left at its unused default.
            q.setOptionA("");
            q.setOptionB("");
            q.setOptionC("");
            q.setOptionD("");
            q.setCorrectAnswer(Question.Answer.A);
            q.setCorrectText(truncate(correctText, 500));
            q.setExplanation(truncate(text(map.get("explanation")), 2000));
            q.setDifficulty(effective);
            q.setMarks(marksFor(effective));
            q.setQuestionType(normalisedType);
            q.setActive(true);
            q.setSource(Question.Source.AI);
            q.setSourceResource(truncate(resourceTitle, 255));
            return q;
        }

        String a = text(map.get("option_a"));
        String b = text(map.get("option_b"));
        String c = text(map.get("option_c"));
        String d = text(map.get("option_d"));
        String answer = text(map.get("correct_answer")).toUpperCase(Locale.ROOT);

        if (text.isEmpty() || a.isEmpty() || b.isEmpty() || c.isEmpty() || d.isEmpty()) {
            return null;
        }
        if (new HashSet<>(List.of(a, b, c, d)).size() != 4) {
            return null;
        }
        Question.Answer correct;
        try {
            correct = Question.Answer.valueOf(answer);
        } catch (IllegalArgumentException | NullPointerException ex) {
            return null;
        }

        Question q = new Question();
        q.setTopic(topic);
        q.setQuestionText(truncate(text, 2000));
        q.setOptionA(truncate(a, 500));
        q.setOptionB(truncate(b, 500));
        q.setOptionC(truncate(c, 500));
        q.setOptionD(truncate(d, 500));
        q.setCorrectAnswer(correct);
        q.setExplanation(truncate(text(map.get("explanation")), 2000));
        q.setDifficulty(effective);
        q.setMarks(marksFor(effective));
        q.setQuestionType("MCQ");
        q.setActive(true);
        q.setSource(Question.Source.AI);
        q.setSourceResource(truncate(resourceTitle, 255));
        return q;
    }

    /**
     * The videos this student has actually played in the topic, most recently
     * watched first. The resource the student just came from is put at the
     * front so its clips are used even when older videos are longer.
     */
    private List<ResourceView> videoViewsFor(Student student, Topic topic, ResourceView preferred) {
        List<ResourceView> views = resourceViewRepository
                .findByStudentAndTopicOrderByLastViewedAtDesc(student, topic);
        List<ResourceView> out = new ArrayList<>();
        if (isVideoSource(preferred)) {
            out.add(preferred);
        }
        for (ResourceView candidate : views) {
            if (out.size() >= MAX_VIDEO_SOURCES) {
                break;
            }
            if (candidate == preferred || out.contains(candidate) || !isVideoSource(candidate)) {
                continue;
            }
            out.add(candidate);
        }
        return out;
    }

    private static boolean isVideoSource(ResourceView view) {
        return view != null
                && view.getResourceType() == ResourceView.ResourceType.VIDEO
                && view.getWatchedSeconds() != null
                && view.getWatchedSeconds() >= MIN_VIDEO_WATCHED_SECONDS
                && youtubeVideoId(view.getResourceUrl()) != null;
    }

    /**
     * Validates one clip question from the AI service and maps it onto our
     * entity. Returns null for anything that is not a four-option MCQ tied to a
     * real 30s or 60s YouTube clip.
     */
    private Question toVideoQuestion(Object row, Topic topic,
                                     Question.Difficulty fallbackDifficulty,
                                     String resourceTitle) {
        if (!(row instanceof Map<?, ?> map)) {
            return null;
        }
        String videoUrl = text(map.get("video_url"));
        if (youtubeVideoId(videoUrl) == null) {
            return null;
        }
        Integer start = asInt(map.get("start_seconds"));
        Integer end = asInt(map.get("end_seconds"));
        Integer clipSeconds = asInt(map.get("clip_seconds"));
        if (start == null || start < 0 || end == null || end <= start) {
            return null;
        }
        if (clipSeconds == null) {
            clipSeconds = end - start;
        }
        if ((clipSeconds != 30 && clipSeconds != 60) || end - start != clipSeconds) {
            return null;
        }

        String questionText = text(map.get("question_text"));
        String a = text(map.get("option_a"));
        String b = text(map.get("option_b"));
        String c = text(map.get("option_c"));
        String d = text(map.get("option_d"));
        String answer = text(map.get("correct_answer")).toUpperCase(Locale.ROOT);
        if (questionText.isEmpty() || a.isEmpty() || b.isEmpty() || c.isEmpty() || d.isEmpty()) {
            return null;
        }
        if (new HashSet<>(List.of(a, b, c, d)).size() != 4) {
            return null;
        }
        Question.Answer correct;
        try {
            correct = Question.Answer.valueOf(answer);
        } catch (IllegalArgumentException | NullPointerException ex) {
            return null;
        }

        String title = text(map.get("video_title"));
        if (title.isEmpty()) {
            title = resourceTitle == null ? "" : resourceTitle;
        }
        Question.Difficulty difficulty = parseDifficulty(text(map.get("difficulty")));
        Question q = new Question();
        q.setTopic(topic);
        q.setQuestionText(truncate(questionText, 2000));
        q.setOptionA(truncate(a, 500));
        q.setOptionB(truncate(b, 500));
        q.setOptionC(truncate(c, 500));
        q.setOptionD(truncate(d, 500));
        q.setCorrectAnswer(correct);
        q.setExplanation(truncate(text(map.get("explanation")), 2000));
        q.setDifficulty(difficulty == null ? fallbackDifficulty : difficulty);
        q.setMarks(marksFor(q.getDifficulty()));
        q.setQuestionType("MCQ");
        q.setActive(true);
        q.setSource(Question.Source.AI);
        q.setSourceResource(truncate(title, 255));
        q.setVideoUrl(truncate(videoUrl, 500));
        q.setVideoTitle(truncate(title, 255));
        q.setVideoStartSeconds(start);
        q.setVideoEndSeconds(end);
        q.setVideoClipSeconds(clipSeconds);
        return q;
    }

    /** The 11-character id of a specific YouTube video, or null for anything else. */
    static String youtubeVideoId(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        try {
            java.net.URI uri = java.net.URI.create(url.trim());
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            if (host.startsWith("www.")) {
                host = host.substring(4);
            } else if (host.startsWith("m.")) {
                host = host.substring(2);
            }
            String candidate = "";
            if ("youtu.be".equals(host)) {
                String path = uri.getPath();
                if (path != null) {
                    for (String part : path.split("/")) {
                        if (!part.isBlank()) {
                            candidate = part;
                            break;
                        }
                    }
                }
            } else if ("youtube.com".equals(host)) {
                String query = uri.getQuery();
                if (query != null) {
                    for (String pair : query.split("&")) {
                        if (pair.startsWith("v=")) {
                            candidate = pair.substring(2);
                            break;
                        }
                    }
                }
                if (candidate.isEmpty()) {
                    String path = uri.getPath();
                    String[] parts = path == null ? new String[0] : path.split("/");
                    for (int i = 0; i + 1 < parts.length; i++) {
                        if ("shorts".equals(parts[i]) || "embed".equals(parts[i])
                                || "live".equals(parts[i]) || "v".equals(parts[i])) {
                            candidate = parts[i + 1];
                            break;
                        }
                    }
                }
            }
            return candidate.matches("[A-Za-z0-9_-]{11}") ? candidate : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private BigDecimal marksFor(Question.Difficulty difficulty) {
        return switch (difficulty) {
            case INTERMEDIATE -> BigDecimal.valueOf(2);
            case ADVANCED -> BigDecimal.valueOf(3);
            default -> BigDecimal.ONE;
        };
    }

    private Question.Difficulty parseDifficulty(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Question.Difficulty.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private ResourceView.ResourceType parseType(String value) {
        if (value == null || value.isBlank()) {
            return ResourceView.ResourceType.VIDEO;
        }
        try {
            return ResourceView.ResourceType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return ResourceView.ResourceType.VIDEO;
        }
    }

    /** Only stores http(s) URLs pointing at the resource hosts we link to. */
    private String sanitiseUrl(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        String value = url.trim();
        String lower = value.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return "";
        }
        try {
            return isAllowedHost(java.net.URI.create(value).getHost()) ? value : "";
        } catch (IllegalArgumentException ex) {
            return "";
        }
    }

    /** True for a host on the allow list, including any subdomain of one. */
    static boolean isAllowedHost(String host) {
        if (host == null || host.isBlank()) {
            return false;
        }
        String value = host.trim().toLowerCase(Locale.ROOT);
        for (String allowed : ALLOWED_HOSTS) {
            if (value.equals(allowed) || value.endsWith("." + allowed)) {
                return true;
            }
        }
        return false;
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    /** A whole number, or null when the value is missing or not one. */
    private static Integer asInt(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** A strictly positive number of seconds, or null. */
    private static Integer positive(Integer value) {
        return value == null || value <= 0 ? null : value;
    }

    /** A player that reports a position past the end of its own video is ignored. */
    private static Integer clampToDuration(Integer seconds, Integer duration) {
        if (seconds == null || duration == null) {
            return seconds;
        }
        return Math.min(seconds, duration);
    }

    /** "8:12 of 20:04 watched", the one line the student sees next to the button. */
    private static String progressLabel(Integer watched, Integer duration) {
        if (watched == null) {
            return null;
        }
        String head = clock(watched);
        return duration == null ? head + " watched" : head + " of " + clock(duration) + " watched";
    }

    private static String clock(int totalSeconds) {
        int seconds = Math.max(0, totalSeconds);
        int hours = seconds / 3600;
        int minutes = (seconds % 3600) / 60;
        int rest = seconds % 60;
        return hours > 0
                ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, rest)
                : String.format(Locale.ROOT, "%d:%02d", minutes, rest);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    /** Lowercase, strip punctuation and collapse whitespace so near-duplicates collide. */
    static String normalise(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    static String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    static TopicResourceDto.GeneratedQuestion toGenerated(Question q) {
        return new TopicResourceDto.GeneratedQuestion(
                q.getQuestionId(),
                q.getQuestionText(),
                q.getOptionA(),
                q.getOptionB(),
                q.getOptionC(),
                q.getOptionD(),
                q.getDifficulty().name(),
                q.getSource() == null ? "SEED" : q.getSource().name(),
                false,
                null,
                null,
                false,
                null);
    }
}
