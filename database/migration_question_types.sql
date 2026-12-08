-- ============================================================================
-- Supports mixed question types in the learned-check test.
--
-- A test generated from "I have learned up to here" now contains multiple
-- choice, fill-in-the-blank and short-answer questions instead of MCQs only.
-- MCQ questions keep using option_a..option_d and correct_answer; the written
-- types store their model answer in the new correct_text column and the empty
-- option columns are written as blank strings.
--
-- Run this once on a database created from an older schema.sql. New installs
-- already get these columns from schema.sql. Hibernate's ddl-auto=update also
-- adds them automatically, so running this is only needed if you prefer an
-- explicit migration.
-- ============================================================================

ALTER TABLE questions
  ADD COLUMN correct_text VARCHAR(500) NULL AFTER correct_answer;

ALTER TABLE test_questions
  ADD COLUMN answer_text VARCHAR(500) NULL AFTER selected_answer;

ALTER TABLE question_attempts
  ADD COLUMN answer_text VARCHAR(500) NULL AFTER selected_answer;
