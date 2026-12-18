package com.student.performance.service;

import com.student.performance.dto.TestDto;

import java.util.Map;

public interface TestService {

    TestDto.ActiveTestResponse startTest(Long studentId, TestDto.StartTestRequest request);

    TestDto.ActiveTestResponse retest(Long testId, Long studentId);

    TestDto.ActiveTestResponse getActiveTest(Long studentId);

    TestDto.TestResultDto submitTest(Long testId, Long studentId, TestDto.SubmitTestRequest request);

    TestDto.TestResultDto getResult(Long testId, Long studentId);

    java.util.List<TestDto.TestListItem> getTestHistory(Long studentId);

    java.util.List<TestDto.ReviewedTestQuestion> getReviewedTestQuestions(Long studentId);

    /**
     * Asks the AI service for a short weakness narrative about a test result.
     * The test is re-read from the database here so a student cannot feed
     * invented scores to the model from the browser.
     */
    Map<String, Object> weaknessSummary(Long testId, Long studentId);

    void expireTimedOutTests();
}
