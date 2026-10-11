package com.student.performance.controller;

import com.student.performance.dto.ApiResponse;
import com.student.performance.dto.LessonDto;
import com.student.performance.service.LessonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/lessons")
@Tag(name = "Lessons", description = "W3Schools-style topic tutorials with inline practice questions")
public class LessonController {

    private final LessonService lessonService;

    public LessonController(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    @GetMapping("/topic/{topicId}")
    @Operation(summary = "Get a W3Schools-style tutorial and practice questions for a topic")
    public ResponseEntity<ApiResponse<LessonDto.LessonResponse>> lessonForTopic(@PathVariable Long topicId) {
        return ResponseEntity.ok(ApiResponse.ok(lessonService.lessonForTopic(topicId)));
    }
}
