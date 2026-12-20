# SmashFlow — Hệ thống Quản lý Sân Cầu Lông & AI Chatbot

![Java](https://img.shields.io/badge/Java-25-ED8B00?style=flat&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-6DB33F?style=flat&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?style=flat&logo=react&logoColor=black)
![Vite](https://img.shields.io/badge/Vite-8-646CFF?style=flat&logo=vite&logoColor=white)
![Tailwind CSS](https://img.shields.io/badge/Tailwind%20CSS-4-06B6D4?style=flat&logo=tailwindcss&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Supabase-4169E1?style=flat&logo=postgresql&logoColor=white)

> **Trải nghiệm trực tiếp:** https://smashflow-dgb.pages.dev/

**SmashFlow** là nền tảng quản lý và đặt sân cầu lông toàn diện, tích hợp **AI Chatbot thông minh** hỗ trợ tra cứu sân trống, tư vấn bảng giá/dịch vụ/ưu đãi và tạo bản nháp đặt sân theo thời gian thực. Hệ thống phục vụ đầy đủ quy trình vận hành cho cả 4 nhóm người dùng: **Khách vãng lai**, **Khách hàng**, **Nhân viên** và **Quản lý**.

---

## Mục lục

- [Tính năng chính](#tính-năng-chính)
- [Kiến trúc hệ thống](#kiến-trúc-hệ-thống)
- [Công nghệ sử dụng](#công-nghệ-sử-dụng)
- [Cấu trúc thư mục](#cấu-trúc-thư-mục)
- [Hướng dẫn cài đặt & Chạy Local](#hướng-dẫn-cài-đặt--chạy-local)
- [Kiểm thử](#kiểm-thử)
- [Triển khai (CI/CD & Production)](#triển-khai-cicd--production)
- [Tài liệu kỹ thuật liên quan](#tài-liệu-kỹ-thuật-liên-quan)

---

## Tính năng chính

### Khách vãng lai (Guest)
- Xem danh sách sân, thông tin chi tiết, hình ảnh, lịch trống theo khung giờ và bảng giá.
- Trải nghiệm **AI Chatbot** trực tiếp không cần đăng nhập (áp dụng giới hạn lượt theo phiên/phút/ngày qua `GuestChatLimit`).
- Tạo bản nháp đặt sân lẻ hoặc đặt lịch cố định và tự động giữ trạng thái khi chuyển qua bước đăng nhập.

### Khách hàng (Customer)
- **Tài khoản & Bảo mật**: Đăng ký, xác thực email, đăng nhập bằng JWT + Refresh Token, quên/đặt lại mật khẩu và cập nhật hồ sơ cá nhân.
- **Đặt sân lẻ & Đặt lịch cố định**: Chọn khung giờ linh hoạt, tự động kiểm tra trùng lịch ở tầng database và dịch vụ, tự động tính chiết khấu cho lịch cố định.
- **Quản lý đơn đặt sân**: Xem danh sách và chi tiết đơn đặt sân, xác nhận thanh toán/mã QR, đổi lịch, hủy đơn theo chính sách và nhận email thông báo tự động.
- **AI Chatbot nâng cao**:
  - Tra cứu sân trống theo ngày/giờ (hỗ trợ múi giờ Việt Nam), tư vấn dịch vụ đang hoạt động và chính sách chiết khấu từ dữ liệu thực trong hệ thống.
  - Hỗ trợ xây dựng bản nháp đặt sân lẻ/cố định và chuyển tiếp (handoff) sang màn hình đặt sân để kiểm tra lại lần cuối trước khi xác nhận.
  - Chuyển tiếp thông tin liên hệ nhân viên hỗ trợ khi vượt ngoài phạm vi trả lời tự động.

### Nhân viên (Staff)
- Tra cứu nhanh đơn đặt sân lẻ và đặt lịch cố định.
- Tạo đơn đặt sân trực tiếp tại quầy cho khách hàng.
- Quản lý vòng đời đơn đặt sân: **Check-in**, **Hoàn tất**, **Đánh dấu không đến (No-show)**, **Xác nhận thanh toán & Quyết toán**.
- Thêm/xóa dịch vụ đi kèm (add-ons) vào đơn đặt sân; hỗ trợ đổi lịch hoặc hủy đơn cho khách.

### Quản lý (Manager)
- **Quản lý sân**: Thêm/sửa/xóa sân, cấu hình khung giờ hoạt động và tải ảnh sân trực tiếp lên **Supabase Storage**.
- **Cấu hình giá & Chiết khấu**: Thiết lập giá giờ thường, giá giờ cao điểm và mức chiết khấu theo thời lượng đặt lịch cố định.
- **Quản lý dịch vụ**: Quản lý danh mục dịch vụ đi kèm (nước uống, thuê vợt, cầu...) có lưu lịch sử thay đổi.
- **Quản lý nhân sự & Khách hàng**: Quản lý tài khoản nhân viên và danh sách khách hàng.
- **Quản lý FAQ & AI Chatbot**: Cập nhật kho kiến thức FAQ dùng cho hệ thống hỏi đáp.
- **Báo cáo & Thống kê**: Theo dõi doanh thu và tình hình vận hành sân.

---

## Kiến trúc hệ thống

Hệ thống được thiết kế theo mô hình **Frontend SPA** kết hợp **Backend Modular Monolith**, tách biệt rõ ràng từng miền nghiệp vụ trong `com.smashflow.backend.modules`:
- `booking` (`single`, `recurring`, `addon`, `staff`, `notification`)
- `chatbot`
- `court`
- `faq`
- `identity`
- `pricing`
- `report`

```mermaid
flowchart LR
    User["Người dùng (Khách / Nhân viên / Quản lý)"] --> FE["Frontend (React 19 + Vite / Cloudflare Pages)"]
    FE -->|"Proxy /api/*"| BE["Backend (Spring Boot 4.1.1 / Azure App Service)"]
    BE --> DB["Supabase PostgreSQL (Flyway Migrations)"]
    BE --> Storage["Supabase Storage (Ảnh sân)"]
    BE --> AI["AI Provider (Gemini / OpenAI)"]
    BE --> Mail["SMTP / Mailpit (Docker)"]
```

---

## Công nghệ sử dụng

| Lớp hệ thống | Công nghệ & Phiên bản |
| :--- | :--- |
| **Backend** | Java 25, Spring Boot 4.1.1, Spring Security (JWT `jjwt 0.12.6` + Refresh Token), Spring Data JPA & JDBC, Spring Validation, Spring Mail, Lombok |
| **Frontend** | React 19, Vite 8, Tailwind CSS 4, React Router 7, Axios, React Hook Form + Zod, Lucide React, React Hot Toast, React Markdown (`remark-gfm`) |
| **Cơ sở dữ liệu & Lưu trữ** | PostgreSQL (Supabase), Flyway Migration (`V1`–`V18`), Supabase Storage |
| **AI & Email** | Gemini API / OpenAI-compatible API, Mailpit (Docker cho môi trường local), SMTP thật (production) |
| **Kiểm thử & Chất lượng** | JUnit / Spring Boot Test, JaCoCo (`0.8.14`), Node Test Runner, ESLint 10 |
| **Triển khai (CI/CD)** | GitHub Actions, Azure App Service (Backend), Cloudflare Pages & Pages Functions (Frontend) |

---

## Cấu trúc thư mục

```text
BadmintonCourtManagement-AI_chatbot-/
├── .github/
│   └── workflows/
│       └── deploy-backend.yml          # CI/CD build & deploy backend lên Azure App Service
├── app/
│   ├── docker-compose.yml              # Chạy Mailpit (SMTP local tại cổng 1025 & UI tại 8025)
│   ├── backend/                        # Spring Boot Modular Monolith API
│   │   ├── .env.example                # Mẫu biến môi trường cho backend
│   │   ├── pom.xml                     # Cấu hình Maven, dependencies & JaCoCo
│   │   └── src/
│   │       ├── main/java/com/smashflow/backend/
│   │       │   ├── common/             # Cấu hình bảo mật, ngoại lệ, Supabase Storage
│   │       │   └── modules/            # booking, chatbot, court, faq, identity, pricing, report
│   │       ├── main/resources/
│   │       │   ├── application.properties
│   │       │   └── db/migration/       # 18 bản Flyway SQL migrations (V1–V18)
│   │       └── test/                   # Unit tests & SQL test fixtures
│   └── Frontend/                       # React + Vite SPA
│       ├── .env.example                # Mẫu biến môi trường cho frontend
│       ├── functions/api/[[path]].js   # Cloudflare Pages Function proxy /api/* sang backend
│       ├── package.json
│       └── src/
│           ├── components/             # UI dùng chung, layout, cửa sổ AI Chatbot
│           ├── context/                # Quản lý trạng thái xác thực (AuthContext)
│           ├── pages/                  # auth/, customer/, staff/, manager/, system/
│           ├── routes/                 # Phân quyền định tuyến (AppRoutes, RoleRoute)
│           └── utils/                  # Tiện ích & unit test cho luồng chatbot draft
├── docs/
│   └── AI_CHATBOT_IMPLEMENTATION.md    # Đặc tả kỹ thuật chi tiết & quy trình kiểm thử AI Chatbot
└── scripts/
    ├── chatbot-smoke.mjs               # Script kiểm thử nhanh (smoke test) cho Chatbot API
    └── guest-booking-smoke.cjs         # Script kiểm thử nhanh luồng đặt sân khách vãng lai
```

---

## Hướng dẫn cài đặt & Chạy Local

### Yêu cầu môi trường
- **Java 25** (JDK 25)
- **Node.js 20+** và **npm**
- **Docker** (khuyên dùng để chạy Mailpit kiểm thử gửi email local)
- **PostgreSQL / Supabase** (cơ sở dữ liệu và Storage bucket `court-images`)

### Bước 1: Clone dự án

```bash
git clone https://github.com/Xoai1405/BadmintonCourtManagement-AI_chatbot-.git
cd BadmintonCourtManagement-AI_chatbot-
```

### Bước 2: Khởi chạy Mailpit (nhận email local)

```bash
cd app
docker compose up -d
```

- Cổng SMTP nhận mail: `localhost:1025`
- Giao diện web xem hộp thư: `http://localhost:8025`

### Bước 3: Cấu hình biến môi trường Backend

Tạo file `app/backend/.env` dựa trên `app/backend/.env.example`:

```bash
cp app/backend/.env.example app/backend/.env
```

Các nhóm biến môi trường chính trong `app/backend/.env`:

| Biến môi trường | Bắt buộc | Mặc định / Ghi chú |
| :--- | :---: | :--- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Có | Chuỗi kết nối PostgreSQL (Supabase) |
| `JWT_SECRET` | Có | Chuỗi Base64 dùng để ký JWT |
| `SUPABASE_URL`, `SUPABASE_SECRET_KEY` | Có | Cấu hình Supabase Storage lưu ảnh sân |
| `SUPABASE_STORAGE_BUCKET` | Không | `court-images` |
| `PORT` | Không | `8081` (trên Azure đặt `80`) |
| `FRONTEND_URL` | Không | `http://localhost:5173` (không có `/` ở cuối) |
| `JWT_EXPIRATION_MS` | Không | `18000000` (5 tiếng) |
| `DB_POOL_SIZE` | Không | `5` |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_FROM` | Không | Mặc định trỏ về Mailpit `localhost:1025` |
| `GEMINI_API_KEY`, `GEMINI_MODEL` | Không | Cấu hình Gemini cho AI Chatbot |
| `OPENAI_API_KEY`, `OPENAI_MODEL`, `OPENAI_BASE_URL` | Không | Cấu hình OpenAI-compatible cho AI Chatbot |
| `CHATBOT_SUPPORT_EMAIL`, `CHATBOT_SUPPORT_PHONE` | Không | Thông tin liên hệ nhân viên khi chatbot chuyển tiếp hỗ trợ |

> **Lưu ý:** Nếu để trống khóa API của AI (`GEMINI_API_KEY` / `OPENAI_API_KEY`), toàn bộ hệ thống quản lý & đặt sân vẫn hoạt động bình thường, chỉ tính năng trả lời tự động của AI Chatbot không phản hồi.

### Bước 4: Chạy Backend

Từ thư mục `app/backend`:

- **Windows (PowerShell / CMD):**
  ```powershell
  .\mvnw.cmd spring-boot:run
  ```
- **Linux / macOS:**
  ```bash
  ./mvnw spring-boot:run
  ```

Khi khởi động, Flyway sẽ tự động áp dụng các bản migration (`V1`–`V18`). API mặc định chạy tại `http://localhost:8081`.

### Bước 5: Cấu hình & Chạy Frontend

Tạo file `app/Frontend/.env` (tham khảo `app/Frontend/.env.example`):

```dotenv
VITE_API_BASE_URL=http://localhost:8081
VITE_CHATBOT_MOCK=false
```

Cài đặt thư viện và khởi chạy từ thư mục `app/Frontend`:

```bash
npm install
npm run dev
```

Ứng dụng web mặc định chạy tại `http://localhost:5173`.

---

## Kiểm thử

### 1. Kiểm thử Backend (Unit Tests & JaCoCo Coverage)

Từ thư mục `app/backend`:

```powershell
# Chạy toàn bộ unit tests và xuất báo cáo độ phủ JaCoCo (target/site/jacoco/index.html)
.\mvnw.cmd test
```

Dữ liệu SQL mẫu phục vụ kiểm thử tích hợp/hiệu năng được đặt tại `app/backend/src/test/resources/db/testdata/`.

### 2. Kiểm thử Frontend (Unit Tests, Lint & Build)

Từ thư mục gốc của dự án:

```bash
node --test --test-isolation=none app/Frontend/src/utils/chatbotBookingDraft.test.mjs
```

Từ thư mục `app/Frontend`:

```bash
npm run lint
npm run build
```

### 3. Smoke Tests (kiểm thử nhanh với server đang chạy)

```powershell
# Kiểm thử nhanh luồng Chatbot (không tạo đơn, không tốn AI token)
$env:CHATBOT_TEST_URL="http://localhost:8081"
$env:CHATBOT_TEST_TOKEN="<customer_access_token>"
node scripts/chatbot-smoke.mjs
```

Ngoài ra có thể tham khảo thêm `scripts/guest-booking-smoke.cjs` để kiểm thử nhanh luồng duyệt sân và đặt sân của khách vãng lai.

---

## Triển khai (CI/CD & Production)

- **Frontend (Cloudflare Pages):**
  - Địa chỉ triển khai: https://smashflow-dgb.pages.dev/
  - Sử dụng Cloudflare Pages Function tại `app/Frontend/functions/api/[[path]].js` để chuyển tiếp toàn bộ request `/api/*` sang Backend thông qua biến môi trường `BACKEND_URL` trên Cloudflare (giữ nguyên method, header `Authorization`, `Cookie`, `Set-Cookie` và `Origin`).
- **Backend (Azure App Service):**
  - Tự động build và deploy lên ứng dụng Azure `smashflow-api` thông qua GitHub Actions (`.github/workflows/deploy-backend.yml`) mỗi khi push lên nhánh `main` có thay đổi trong `app/backend/**` (hoặc kích hoạt thủ công bằng `workflow_dispatch`).
  - Yêu cầu secret `AZURE_WEBAPP_PUBLISH_PROFILE` trong GitHub Repository Secrets và các biến môi trường runtime (tương ứng `app/backend/.env.example`, với `PORT=80`) trên Azure App Service.

---

## Tài liệu kỹ thuật liên quan

- [Đặc tả kỹ thuật & quy trình kiểm thử AI Chatbot (`docs/AI_CHATBOT_IMPLEMENTATION.md`)](docs/AI_CHATBOT_IMPLEMENTATION.md)
