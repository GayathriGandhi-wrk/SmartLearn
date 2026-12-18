package com.student.performance.service.impl;

import com.student.performance.dto.PredictionDto;
import com.student.performance.entity.Question;
import com.student.performance.entity.Student;
import com.student.performance.repository.ChatHistoryRepository;
import com.student.performance.repository.PredictionRepository;
import com.student.performance.repository.QuestionRepository;
import com.student.performance.repository.StudentRepository;
import com.student.performance.repository.SubjectRepository;
import com.student.performance.repository.TopicRepository;
import com.student.performance.repository.WeakSubjectRepository;
import com.student.performance.service.AiServiceClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The rule under test: when the AI service is unreachable the chatbot still
 * answers the student's doubt from the syllabus matches it already fetched,
 * instead of replying with a canned "look in the Subjects section" message.
 */
class ChatbotServiceImplTest {

    private StudentRepository studentRepository;
    private QuestionRepository questionRepository;
    private AiServiceClient aiServiceClient;
    private ChatbotServiceImpl service;

    @BeforeEach
    void setUp() {
        studentRepository = mock(StudentRepository.class);
        questionRepository = mock(QuestionRepository.class);
        aiServiceClient = mock(AiServiceClient.class);

        Student student = new Student();
        student.setStudentId(42L);
        when(studentRepository.findById(42L)).thenReturn(Optional.of(student));

        service = new ChatbotServiceImpl(
                mock(ChatHistoryRepository.class),
                studentRepository,
                mock(PredictionRepository.class),
                mock(WeakSubjectRepository.class),
                mock(TopicRepository.class),
                mock(SubjectRepository.class),
                questionRepository,
                aiServiceClient);

        // The AI service is down: every call falls back to the local reply.
        when(aiServiceClient.chat(anyString(), any(), any(), any()))
                .thenReturn(new HashMap<>(Map.of("available", false)));
    }

    private void bankContains(String questionText, String answer, String explanation) {
        Question question = new Question();
        question.setQuestionId(1895L);
        question.setQuestionText(questionText);
        question.setCorrectText(answer);
        question.setExplanation(explanation);
        when(questionRepository.searchByQuestionText(anyString())).thenReturn(List.of(question));
    }

    @Test
    @DisplayName("A MAC address doubt is answered from the question bank, not with the canned reply")
    void answersDoubtFromQuestionBankWhenAiServiceIsDown() {
        bankContains("What does MAC stand for in the term MAC address?",
                "Media Access Control",
                "In LAN addressing, MAC stands for Media Access Control, the sublayer that handles framing.");

        PredictionDto.ChatbotResponse response =
                service.chat(42L, "explain me what is MAC address", null, null);

        assertThat(response.reply()).contains("MAC stand for");
        assertThat(response.reply()).contains("Media Access Control");
        assertThat(response.reply()).doesNotContain("That's a great question");
        assertThat(response.intent()).isEqualTo("CONCEPT_EXPLANATION");
    }

    @Test
    @DisplayName("A greeting is still a greeting, and 'which' is not mistaken for 'hi'")
    void greetingIsNotMatchedBySubstring() {
        PredictionDto.ChatbotResponse greeting = service.chat(42L, "hi", null, null);
        assertThat(greeting.reply()).startsWith("Hello!");

        bankContains("Which OSI layer do Ethernet switches primarily operate on?",
                "Data Link layer",
                "Ethernet switches forward frames based on MAC addresses.");
        PredictionDto.ChatbotResponse question = service.chat(42L, "which layer uses mac addresses", null, null);
        assertThat(question.reply()).doesNotStartWith("Hello!");
    }

    @Test
    @DisplayName("Without any syllabus match the student still gets a useful next step")
    void genericReplyWhenNothingMatches() {
        PredictionDto.ChatbotResponse response = service.chat(42L, "zzz qqq unknown thing", null, null);

        assertThat(response.reply()).contains("Subjects section");
        assertThat(response.reply()).isNotEqualTo("");
    }
}
