-- Adds per-student topic completion, used by the "Completed" button below a
-- video and the green Completed badge in the My Subjects topic list.
-- Safe to run on an existing database; Hibernate ddl-auto=update also creates
-- this table on its own, so this script is only needed when the app cannot.

USE student_performance_db;

CREATE TABLE IF NOT EXISTS topic_completions (
  completion_id  BIGINT    NOT NULL AUTO_INCREMENT,
  student_id     BIGINT    NOT NULL,
  topic_id       BIGINT    NOT NULL,
  completed_at   DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (completion_id),
  UNIQUE KEY uq_topic_completion (student_id, topic_id),
  KEY idx_topic_completion_topic (topic_id),
  CONSTRAINT fk_topic_completion_student FOREIGN KEY (student_id) REFERENCES students (student_id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_topic_completion_topic FOREIGN KEY (topic_id) REFERENCES topics (topic_id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB;
