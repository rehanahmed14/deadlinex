-- DeadlineX V3: WhatsApp notification preferences & Email Login OTP

ALTER TABLE users
    ADD COLUMN whatsapp_number VARCHAR(30) NULL,
    ADD COLUMN whatsapp_enabled BIT(1) NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS email_otps (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    code_hash VARCHAR(128) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used BIT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_email_otp_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX idx_email_otp_user (user_id)
);
