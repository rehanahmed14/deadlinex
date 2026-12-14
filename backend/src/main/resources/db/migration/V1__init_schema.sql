-- DeadlineX Initial MySQL Schema (Flyway V1)

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(180) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    college_name VARCHAR(180),
    daily_study_hours DOUBLE NOT NULL DEFAULT 4.0,
    theme_preference VARCHAR(20) NOT NULL DEFAULT 'dark',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT idx_users_email UNIQUE (email)
);

CREATE TABLE IF NOT EXISTS tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    subject VARCHAR(120) NOT NULL,
    category VARCHAR(30) NOT NULL,
    deadline DATETIME(6) NOT NULL,
    estimated_minutes INT NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    priority_score DOUBLE NOT NULL DEFAULT 0.0,
    priority_level VARCHAR(20) NOT NULL,
    urgency_score DOUBLE NOT NULL DEFAULT 0.0,
    difficulty_score DOUBLE NOT NULL DEFAULT 0.0,
    time_requirement_score DOUBLE NOT NULL DEFAULT 0.0,
    completed_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_task_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX idx_tasks_user_deadline (user_id, deadline),
    INDEX idx_tasks_user_status (user_id, status),
    INDEX idx_tasks_user_priority (user_id, priority_score)
);

CREATE TABLE IF NOT EXISTS study_availabilities (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    day_of_week VARCHAR(15) NOT NULL,
    available_minutes INT NOT NULL DEFAULT 240,
    preferred_start_time TIME(6) NOT NULL,
    preferred_end_time TIME(6) NOT NULL,
    active BIT(1) NOT NULL DEFAULT 1,
    CONSTRAINT fk_availability_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uk_availability_user_day UNIQUE (user_id, day_of_week)
);

CREATE TABLE IF NOT EXISTS study_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    task_id BIGINT,
    started_at DATETIME(6) NOT NULL,
    last_resumed_at DATETIME(6),
    paused_at DATETIME(6),
    ended_at DATETIME(6),
    accumulated_seconds BIGINT NOT NULL DEFAULT 0,
    duration_seconds BIGINT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL,
    notes VARCHAR(500),
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_session_task FOREIGN KEY (task_id) REFERENCES tasks (id),
    INDEX idx_session_user_status (user_id, status),
    INDEX idx_session_task (task_id)
);

CREATE TABLE IF NOT EXISTS scheduled_tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    task_id BIGINT NOT NULL,
    scheduled_date DATE NOT NULL,
    start_time TIME(6) NOT NULL,
    end_time TIME(6) NOT NULL,
    allocated_minutes INT NOT NULL,
    completed BIT(1) NOT NULL DEFAULT 0,
    manually_rescheduled BIT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_scheduled_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_scheduled_task FOREIGN KEY (task_id) REFERENCES tasks (id),
    INDEX idx_scheduled_user_date (user_id, scheduled_date),
    INDEX idx_scheduled_task (task_id)
);

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    task_id BIGINT,
    type VARCHAR(30) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(500) NOT NULL,
    is_read BIT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_notification_task FOREIGN KEY (task_id) REFERENCES tasks (id),
    CONSTRAINT uk_notification_task_type UNIQUE (user_id, task_id, type),
    INDEX idx_notifications_user_read (user_id, is_read)
);
