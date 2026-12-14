# Kiến trúc CineAI

Modular monolith (Spring Boot) + worker xử lý video bất đồng bộ. Repo này là backend; frontend Next.js ở repo riêng.

```mermaid
flowchart LR
  FE[Frontend repo riêng: Next.js + hls.js] -->|REST /api/v1| API[Spring Boot API]
  API --> PG[(PostgreSQL + pgvector)]
  API --> RD[(Redis)]
  API -->|job transcode| MQ[[RabbitMQ]]
  MQ --> WK[Worker: FFmpeg -> HLS]
  WK --> ST[StorageProvider]
  ST --> R2[(R2/S3)]
  FE -->|tải segment .ts/.m3u8| ST
```

| Module | Trách nhiệm |
|---|---|
| `common` | Cấu hình chung, xử lý lỗi, health check |
| `user` | Đăng ký, đăng nhập (JWT), hồ sơ, danh sách yêu thích |
| `catalog` | Phim, tập, thể loại, tìm kiếm |
| `streaming` | Phát HLS, lưu tiến độ xem, mốc opening/ending để bỏ qua |
| `storage` | Interface `StorageProvider`, adapter `local` (dev) và `s3` (R2 / S3 / MinIO) |
| `ai` | Gợi ý phim (pgvector embeddings), tìm kiếm ngữ nghĩa, tóm tắt, tự phát hiện opening |
| `worker` | Nhận job từ RabbitMQ, cắt video bằng FFmpeg thành HLS và upload |

## Cơ sở dữ liệu

```mermaid
erDiagram
  users {
    bigint id PK
    varchar email UK
    varchar password_hash
    varchar display_name
    varchar role "USER | ADMIN"
  }
  movies {
    bigint id PK
    varchar title
    varchar slug UK
    text description
    int release_year
    int duration_minutes
    varchar type "MOVIE | SERIES"
    varchar poster_url
  }
  genres {
    bigint id PK
    varchar name UK
    varchar slug UK
  }
  episodes {
    bigint id PK
    bigint movie_id FK
    int episode_number "UK cùng movie_id"
    varchar video_status "NO_VIDEO | QUEUED | PROCESSING | READY | FAILED"
    varchar source_key
    varchar hls_master_key
    int duration_seconds
    int intro_start_seconds
    int intro_end_seconds
    int outro_start_seconds
  }
  watch_progress {
    bigint user_id PK
    bigint episode_id PK
    int position_seconds
    boolean completed
    timestamptz updated_at
  }
  movies ||--o{ movie_genres : ""
  genres ||--o{ movie_genres : ""
  movies ||--o{ episodes : ""
  users ||--o{ watch_progress : ""
  episodes ||--o{ watch_progress : ""
```

Schema do Flyway quản lý (`backend/src/main/resources/db/migration`), Hibernate chỉ `validate`.

## Xác thực

- Mật khẩu băm bằng BCrypt.
- Đăng nhập thành công trả về JWT (HS256) chứa email và role, hết hạn sau 24h (`app.jwt.expiration`).
- `JwtAuthenticationFilter` đọc header `Authorization: Bearer ...` và gắn user vào `SecurityContext`, không cần query DB ở mỗi request.
- GET phim / thể loại là công khai; thêm / sửa / xoá cần role `ADMIN`.

## Pipeline video (Phase 2)

```mermaid
sequenceDiagram
  participant A as Admin
  participant API as Spring Boot API
  participant DB as PostgreSQL
  participant MQ as RabbitMQ
  participant W as Worker
  participant S as StorageProvider
  A->>API: POST /episodes/{id}/video (multipart)
  API->>S: lưu episodes/{id}/source/{uuid}.mp4
  API->>DB: video_status = QUEUED
  API-->>A: 202 Accepted
  Note over API,MQ: gửi job SAU KHI commit (@TransactionalEventListener)
  API->>MQ: TranscodeJob {episodeId, sourceKey}
  MQ->>W: job (prefetch 1)
  W->>DB: QUEUED -> PROCESSING (bỏ qua nếu job cũ / trùng)
  W->>S: tải file gốc về thư mục tạm
  W->>W: ffprobe + FFmpeg cắt HLS 360p / 720p / 1080p
  W->>S: upload episodes/{id}/hls/**
  W->>DB: READY + duration (lỗi thì FAILED + processing_error)
```

Điểm thiết kế:

- **Không giữ transaction khi chạy FFmpeg**: mỗi bước đổi trạng thái là một transaction ngắn trong `EpisodeVideoService`.
- **Idempotent**: job mang `sourceKey`; worker chỉ xử lý khi tập đang `QUEUED` với đúng file đó, nên nhận trùng message hoặc job của file cũ đều bị bỏ qua.
- **Gửi job sau commit**: tránh worker nhận job cho dữ liệu đã rollback. Gửi lỗi thì tập chuyển `FAILED` để admin bấm thử lại.
- **Dead-letter queue** `video.transcode.dlq` cho message không đọc được, không lặp vô hạn.
- **HLS adaptive bitrate**: không upscale (video 720p chỉ có 360p + 720p); keyframe ép mỗi 6 giây ở mọi mức nên các segment thẳng hàng, đổi chất lượng và tua mượt.
- **Tách API / worker**: cùng một jar, đặt `WORKER_ENABLED=false` ở instance API; worker scale riêng (`WORKER_CONCURRENCY`).
- **Storage**: `local` phục vụ file qua `/media/episodes/*/hls/**` (file gốc không public); production dùng Cloudflare R2 (không tính phí băng thông ra) với domain CDN qua `S3_PUBLIC_BASE_URL`. Xoá tập / phim thì dọn file sau khi commit (`StorageCleanupEvent`).

## Bỏ qua opening và tiến độ xem

- Mỗi tập có `intro_start/intro_end/outro_start` (giây). Player hiện nút "Bỏ qua opening" trong khoảng intro, và "Tập tiếp theo" (`nextEpisodeId`) khi tới `outro_start`. Hiện admin nhập tay; Phase 3 AI sẽ tự phát hiện.
- Player gọi `PUT /episodes/{id}/progress` định kỳ. Backend upsert 1 câu SQL (`INSERT ... ON CONFLICT`), tự đánh dấu `completed` khi tới ending hoặc 95% thời lượng.
- `GET /episodes/{id}/playback` trả `resumePositionSeconds` để tiếp tục xem; tập đã xem xong thì trả 0.
