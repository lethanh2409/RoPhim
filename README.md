# RoPhim (CineAI) 🎬

Web xem phim kiểu Netflix, không quảng cáo, có tua / tạm dừng / **bỏ qua opening**, video được cắt thành HLS và lưu trên CDN, tích hợp nhiều tính năng AI. Dự án cá nhân để học và làm portfolio **Java Backend (Junior)**.

## Tính năng dự kiến

- 🎥 Phát video HLS (adaptive bitrate), tua, tạm dừng, tiếp tục xem từ chỗ đã dừng
- ⏭️ Bỏ qua opening / ending (mốc thời gian lưu theo tập, AI tự phát hiện)
- ✂️ Pipeline xử lý video: upload → RabbitMQ → FFmpeg cắt HLS → lưu qua `StorageProvider`
- 🤖 AI: gợi ý phim theo sở thích (pgvector), tìm kiếm phim bằng ngôn ngữ tự nhiên, tóm tắt nội dung
- 🔐 Đăng ký / đăng nhập JWT, danh sách yêu thích, lịch sử xem

## Công nghệ

| Lớp | Công nghệ |
|---|---|
| Backend | Java 21, Spring Boot 3, Spring Security, Spring Data JPA, Flyway |
| AI | Spring AI, PostgreSQL pgvector |
| Hạ tầng | PostgreSQL 16, Redis, RabbitMQ, Docker Compose, GitHub Actions |
| Video | FFmpeg (HLS), Cloudflare R2 / S3, adapter CDN kiểu TikTok |
| Frontend | Next.js, hls.js |

Chi tiết kiến trúc: [docs/architecture.md](docs/architecture.md)

## Cấu trúc thư mục

```
cineai/
├── backend/            # Spring Boot (modular monolith)
│   └── src/main/java/com/cineai/
│       ├── common/     # cấu hình chung, health check
│       ├── user/       # tài khoản, JWT
│       ├── catalog/    # phim, tập, thể loại
│       ├── streaming/  # HLS, tiến độ xem, skip opening
│       ├── storage/    # StorageProvider + adapters
│       ├── ai/         # gợi ý, tìm kiếm ngữ nghĩa
│       └── worker/     # xử lý video bất đồng bộ
├── frontend/           # Next.js (sẽ khởi tạo sau)
├── docs/               # tài liệu kiến trúc
└── docker-compose.yml  # Postgres (pgvector), Redis, RabbitMQ
```

## Chạy local

Yêu cầu: JDK 21, Docker.

```bash
cp .env.example .env
docker compose up -d
cd backend
ADMIN_EMAIL=admin@cineai.local ADMIN_PASSWORD=admin123 ./mvnw spring-boot:run
# kiểm tra: curl http://localhost:8080/api/v1/ping
```

Flyway tự tạo bảng và thêm sẵn 8 thể loại khi app khởi động. Nếu đặt `ADMIN_EMAIL` / `ADMIN_PASSWORD`, app tạo sẵn một tài khoản ADMIN để thêm phim.

Chạy test (cần Docker vì integration test dùng Testcontainers PostgreSQL):

```bash
cd backend
./mvnw verify
```

## API (Phase 1)

| Method | Endpoint | Quyền | Mô tả |
|---|---|---|---|
| POST | `/api/v1/auth/register` | Công khai | Đăng ký, trả về JWT |
| POST | `/api/v1/auth/login` | Công khai | Đăng nhập, trả về JWT |
| GET | `/api/v1/users/me` | Đăng nhập | Thông tin tài khoản hiện tại |
| GET | `/api/v1/genres` | Công khai | Danh sách thể loại |
| GET | `/api/v1/movies?keyword=&genre=&year=&type=&page=&size=&sort=` | Công khai | Tìm kiếm, lọc, phân trang phim |
| GET | `/api/v1/movies/{id}`, `/api/v1/movies/slug/{slug}` | Công khai | Chi tiết phim |
| POST / PUT / DELETE | `/api/v1/movies/**`, `/api/v1/genres/**` | ADMIN | Thêm / sửa / xoá |

Gửi token qua header `Authorization: Bearer <accessToken>`. Lỗi trả về theo chuẩn RFC 7807 (`ProblemDetail`), lỗi validate có thêm field `errors`.

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"admin@cineai.local","password":"admin123"}' | jq -r .accessToken)

curl -X POST localhost:8080/api/v1/movies -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"title":"Đất Rừng Phương Nam","releaseYear":2023,"durationMinutes":110,"type":"MOVIE","genreIds":[8]}'
```

## Lộ trình

- [x] Khởi tạo skeleton, CI
- [x] Phase 1: Catalog + User (JPA, Flyway, JWT)
- [ ] Phase 2: Upload + transcode HLS (RabbitMQ, FFmpeg), player + skip opening
- [ ] Phase 3: AI (gợi ý, tìm kiếm ngữ nghĩa, tự phát hiện opening)
- [ ] Phase 4: Frontend Next.js, deploy
