package com.student.performance.service;

import java.util.Map;

public interface AiServiceClient {

    /**
     * Calls the Python Flask AI service to predict student performance.
     * Returns raw JSON response as a Map.
     */
    Map<String, Object> predict(Map<String, Object> features);

    /**
     * Requests SHAP explanation for a prediction.
     */
    Map<String, Object> explainShap(Map<String, Object> features);

    /**
     * Requests LIME explanation for a prediction.
     */
    Map<String, Object> explainLime(Map<String, Object> features);

    /**
     * Requests AI-generated study plan.
     */
    Map<String, Object> generatePlan(Map<String, Object> context);

    /**
     * Chatbot request routed to Gemini or OpenAI.
     *
     * @param context compact student data (weak subjects, latest prediction)
     *                used to keep the answer relevant to the student
     */
    Map<String, Object> chat(String message, String provider,
                             java.util.List<Map<String, String>> history,
                             Map<String, Object> context);

    /**
     * Generates fresh MCQs for a topic the student just studied. The
     * {@code avoid} list holds questions the student already has, so the model
     * does not repeat them.
     *
     * @param concept what the test is actually about - the topic description or
     *                the heading of the video. Naming it keeps the questions on
     *                that concept instead of drifting across the whole subject.
     * @param sourceContent what the resource actually said up to the point the
     *                student reached - video captions or page text. This is what
     *                the questions are written from, so they are about the lesson
     *                rather than about the topic name. Empty falls back to
     *                asking about the concept alone.
     */
    Map<String, Object> generateQuestions(String topic, String subject, String resourceTitle,
                                          String difficulty, int count, java.util.List<String> avoid,
                                          String concept, String sourceContent);

    /**
     * Writes one multiple-choice question for each distinct 30s/60s clip of a
     * video the student has already watched. Each returned question carries the
     * clip's URL and start/end seconds, so the adaptive test can play exactly
     * the part of the lesson the question is about.
     *
     * @param videos the watched videos for this topic, each a map with
     *               {@code url}, {@code title} and {@code watched_seconds}
     * @return a map carrying {@code available}, {@code questions} and
     *         {@code provider}. Never null.
     */
    Map<String, Object> generateVideoQuestions(String topic, String subject, String difficulty,
                                               int count, java.util.List<String> avoid,
                                               java.util.List<Map<String, Object>> videos);

    /**
     * Reads the text of a learning resource so questions can be written from it.
     *
     * <p>For a video {@code maxSeconds} trims the captions to the position the
     * student had reached, which is how "I have learned up to here" is honoured.
     * A page has no position and is returned whole.
     *
     * @return a map carrying {@code available}, {@code text}, {@code source}
     *         (TRANSCRIPT or PAGE), {@code durationSeconds} and a human
     *         readable {@code message} when nothing could be read. Never null.
     */
    Map<String, Object> extractContent(String url, String kind, Integer maxSeconds);

    /**
     * Writes a short, W3Schools-style lesson for a topic: a title, a summary and
     * a handful of sections (heading, body, optional code example, optional
     * note), together with a few inline practice questions.
     *
     * @param topic       the topic to explain, e.g. "Binary Search"
     * @param subject     the subject the topic belongs to, used for context
     * @param difficulty  BEGINNER, INTERMEDIATE or ADVANCED
     * @param description the topic description, when one is stored, so the lesson
     *                    stays on what the syllabus actually covers
     * @return a map carrying {@code title}, {@code summary},
     *         {@code sections}, {@code questions} and {@code provider}. Never null.
     */
    Map<String, Object> generateLesson(String topic, String subject, String difficulty,
                                       String description);

    /**
     * Writes a short, encouraging weakness summary for a completed quiz.
     *
     * @param quizResult compact result data (score, difficulty breakdown and
     *                   only the questions the student got wrong or skipped),
     *                   sent to the Python AI service for LLM analysis
     * @return a map carrying {@code summary}, {@code provider} and
     *         {@code available}. Never null.
     */
    Map<String, Object> weaknessSummary(Map<String, Object> quizResult);
}
