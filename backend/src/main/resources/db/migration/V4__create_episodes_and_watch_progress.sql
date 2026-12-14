-- Mỗi phim có 1..n tập. Phim lẻ (MOVIE) chỉ có tập số 1.
CREATE TABLE episodes (
    id                   BIGSERIAL PRIMARY KEY,
    movie_id             BIGINT       NOT NULL REFERENCES movies (id) ON DELETE CASCADE,
    episode_number       INTEGER      NOT NULL,
    title                VARCHAR(255),
    -- Trạng thái xử lý video: NO_VIDEO -> QUEUED -> PROCESSING -> READY | FAILED
    video_status         VARCHAR(20)  NOT NULL DEFAULT 'NO_VIDEO',
    source_key           VARCHAR(500),
    hls_master_key       VARCHAR(500),
    duration_seconds     INTEGER,
    processing_error     VARCHAR(1000),
    -- Mốc để player hiện nút "Bỏ qua opening" / "Tập tiếp theo" (giây)
    intro_start_seconds  INTEGER,
    intro_end_seconds    INTEGER,
    outro_start_seconds  INTEGER,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_episodes_movie_number UNIQUE (movie_id, episode_number),
    CONSTRAINT ck_episodes_number_positive CHECK (episode_number > 0),
    CONSTRAINT ck_episodes_intro_range CHECK (intro_end_seconds IS NULL OR intro_start_seconds IS NULL
                                              OR intro_end_seconds > intro_start_seconds)
);

-- Tiến độ xem: mỗi user chỉ có 1 dòng cho mỗi tập (upsert khi player gửi lên)
CREATE TABLE watch_progress (
    user_id          BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    episode_id       BIGINT      NOT NULL REFERENCES episodes (id) ON DELETE CASCADE,
    position_seconds INTEGER     NOT NULL CHECK (position_seconds >= 0),
    completed        BOOLEAN     NOT NULL DEFAULT FALSE,
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, episode_id)
);

-- Phục vụ màn "Xem tiếp": lấy các tập đang xem dở mới nhất của user
CREATE INDEX idx_watch_progress_user_updated ON watch_progress (user_id, updated_at DESC);
