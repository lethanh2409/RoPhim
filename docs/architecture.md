# Kiến trúc CineAI

Modular monolith (Spring Boot) + một worker profile xử lý video bất đồng bộ.

```mermaid
flowchart LR
  FE[Next.js + hls.js] -->|REST /api/v1| API[Spring Boot API]
  API --> PG[(PostgreSQL + pgvector)]
  API --> RD[(Redis)]
  API -->|job transcode| MQ[[RabbitMQ]]
  MQ --> WK[Worker: FFmpeg -> HLS]
  WK --> ST[StorageProvider]
  ST --> R2[(R2/S3)]
  ST --> TT[(TikTok-like CDN adapter)]
  FE -->|tải segment .ts/.m3u8| ST
```

| Module | Trách nhiệm |
|---|---|
| `common` | Cấu hình chung, xử lý lỗi, health check |
| `user` | Đăng ký, đăng nhập (JWT), hồ sơ, danh sách yêu thích |
| `catalog` | Phim, tập, thể loại, tìm kiếm |
| `streaming` | Phát HLS, lưu tiến độ xem, mốc opening/ending để bỏ qua |
| `storage` | Interface `StorageProvider` và các adapter lưu trữ |
| `ai` | Gợi ý phim (pgvector embeddings), tìm kiếm ngữ nghĩa, tóm tắt, tự phát hiện opening |
| `worker` | Nhận job từ RabbitMQ, cắt video bằng FFmpeg thành HLS và upload |

## Cơ sở dữ liệu (Phase 1)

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
  movies ||--o{ movie_genres : ""
  genres ||--o{ movie_genres : ""
```

Schema do Flyway quản lý (`backend/src/main/resources/db/migration`), Hibernate chỉ `validate`.

## Xác thực

- Mật khẩu băm bằng BCrypt.
- Đăng nhập thành công trả về JWT (HS256) chứa email và role, hết hạn sau 24h (`app.jwt.expiration`).
- `JwtAuthenticationFilter` đọc header `Authorization: Bearer ...` và gắn user vào `SecurityContext`, không cần query DB ở mỗi request.
- GET phim / thể loại là công khai; thêm / sửa / xoá cần role `ADMIN`.
