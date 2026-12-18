-- ============================================================================
-- Adds video-quest metadata to the question bank.
--
-- The first five questions of a learned check are answered from a short clip
-- of a video the student has already watched. The question row stores exactly
-- which clip it belongs to, so the adaptive test can play the same 30s/60s
-- window before showing the question.
--
-- Run this once on a database created from an older schema.sql. New installs
-- already get these columns from schema.sql. Hibernate's ddl-auto=update also
-- adds them automatically, so running this is only needed if you prefer an
-- explicit migration.
--
-- What it adds to questions:
--   video_url           the specific YouTube watch URL the clip comes from
--   video_title         the title shown above the player
--   video_start_seconds where the clip starts
--   video_end_seconds   where the clip ends
--   video_clip_seconds  30 or 60, kept separately so the UI can label the clip
-- ============================================================================

ALTER TABLE questions
  ADD COLUMN video_url           VARCHAR(500) NULL AFTER source_resource,
  ADD COLUMN video_title         VARCHAR(255) NULL AFTER video_url,
  ADD COLUMN video_start_seconds INT          NULL AFTER video_title,
  ADD COLUMN video_end_seconds   INT          NULL AFTER video_start_seconds,
  ADD COLUMN video_clip_seconds  INT          NULL AFTER video_end_seconds;
