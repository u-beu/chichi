CREATE TABLE users (
    user_id       BIGINT       NOT NULL AUTO_INCREMENT,
    discord_id    BIGINT       NOT NULL,
    pin           VARCHAR(255) NOT NULL,
    created_date  DATETIME(6)  DEFAULT NULL,
    modified_date DATETIME(6)  DEFAULT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_users_discord_id UNIQUE (discord_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user_roles (
    user_id    BIGINT NOT NULL,
    user_roles ENUM('ADMIN', 'GUEST', 'USER') DEFAULT NULL,
    KEY idx_user_roles_user_id (user_id),
    CONSTRAINT fk_user_roles_user_id FOREIGN KEY (user_id) REFERENCES users (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE songs (
    song_id      BIGINT       NOT NULL AUTO_INCREMENT,
    title        VARCHAR(255) NOT NULL,
    uploader     VARCHAR(255) NOT NULL,
    image        VARCHAR(255) DEFAULT NULL,
    video_id     VARCHAR(255) NOT NULL,
    created_date DATETIME(6)  DEFAULT NULL,
    PRIMARY KEY (song_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE song_likes (
    song_like_id BIGINT NOT NULL AUTO_INCREMENT,
    song_id      BIGINT NOT NULL,
    user_id      BIGINT NOT NULL,
    created_at   BIGINT NOT NULL,
    PRIMARY KEY (song_like_id),
    CONSTRAINT uk_song_likes_user_song UNIQUE (user_id, song_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
