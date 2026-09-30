-- FIX-011: accounts and email-verification / password-reset tokens (docs/database.md §2).

CREATE TABLE users (
    id               BINARY(16)   NOT NULL,
    username         VARCHAR(30)  NOT NULL,
    email            VARCHAR(255) NOT NULL,
    password_hash    VARCHAR(255) NOT NULL,
    email_verified   BOOLEAN      NOT NULL DEFAULT FALSE,
    avatar_key       VARCHAR(300) NULL,
    avatar_thumb_key VARCHAR(300) NULL,
    language         VARCHAR(2)   NOT NULL DEFAULT 'EN',
    created_at       DATETIME(6)  NOT NULL,
    updated_at       DATETIME(6)  NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_language CHECK (language IN ('EN', 'ES'))
);

CREATE TABLE auth_tokens (
    id         BINARY(16)  NOT NULL,
    user_id    BINARY(16)  NOT NULL,
    type       VARCHAR(20) NOT NULL,
    token_hash BINARY(32)  NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at    DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_auth_tokens PRIMARY KEY (id),
    CONSTRAINT uk_auth_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_auth_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_auth_tokens_type CHECK (type IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET'))
);

CREATE INDEX ix_auth_tokens_user_type ON auth_tokens (user_id, type);
