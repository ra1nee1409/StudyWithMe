# 🎓 StudyWithMe - Nền Tảng Học Trực Tuyến & Kết Nối Gia Sư 1-Kèm-1

<p align="center">
  <img src="src/main/resources/static/images/logo-icon.png" alt="StudyWithMe Logo" width="90" />
</p>

<p align="center">
  <strong>Hệ thống kết nối Gia sư 1-Kèm-1, Lớp học trực tuyến và Khóa học Video theo kiến trúc Dual Database (SQL Server + MongoDB)</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-orange.svg" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring%20Boot-4.1.1-brightgreen.svg" alt="Spring Boot 4.1.1" />
  <img src="https://img.shields.io/badge/SQL%20Server-2022-blue.svg" alt="SQL Server" />
  <img src="https://img.shields.io/badge/MongoDB-Atlas%20%2F%20Local-green.svg" alt="MongoDB" />
  <img src="https://img.shields.io/badge/Thymeleaf-3.0-red.svg" alt="Thymeleaf" />
  <img src="https://img.shields.io/badge/TailwindCSS-v3-38B2AC.svg" alt="Tailwind CSS" />
  <img src="https://img.shields.io/badge/Payment-PayOS%20VietQR-informational.svg" alt="PayOS VietQR" />
  <img src="https://img.shields.io/badge/Tests-140%2F140%20Passed%20(100%25)-success.svg" alt="Tests" />
</p>

---

## 📖 1. Giới Thiệu Dự Án

**StudyWithMe** là nền tảng công nghệ giáo dục (EdTech) phục vụ kết nối giữa **Học viên** và **Gia sư / Giảng viên**, hỗ trợ học kèm 1-1 theo khung giờ rảnh, lớp học trực tuyến qua Google Meet/Zoom và khóa học video tự học 24/7.

Dự án bao gồm Backend REST API + Web SSR trong repository này và ứng dụng di động cho Học viên tại:
👉 **[StudyWithMe-Android](https://github.com/ra1nee1409/StudyWithMe-Android)**

Kiến trúc **Dual Database (Cơ sở dữ liệu kép)** được tách rõ theo tính chất dữ liệu:
1. **Microsoft SQL Server (RDBMS):** Đảm bảo tính toàn vẹn giao dịch tài chính (ACID), quản lý người dùng (RBAC), hồ sơ chứng chỉ KYC, khóa học, lớp học, đơn hàng, ví tiền và ký quỹ Escrow.
2. **MongoDB (NoSQL - Atlas hoặc Local):** Lưu trữ và truy vấn lịch sử cuộc trò chuyện, tin nhắn thời gian thực giữa học viên và gia sư.

---

## 🏗️ 2. Kiến Trúc Công Nghệ (Tech Stack)

### Backend & Bảo Mật
- **Ngôn ngữ & Framework:** Java 21 LTS, Spring Boot 4.1.1
- **Bảo mật & Xác thực:** Spring Security, JWT (`jjwt 0.12.6`) + Cookie `HttpOnly`, thu hồi token khi đăng xuất/đổi mật khẩu, xác thực STOMP WebSocket theo `userId`/cuộc trò chuyện, phân quyền RBAC (`ROLE_QUAN_TRI`, `ROLE_GIANG_VIEN`, `ROLE_HOC_VIEN`)
- **Dữ liệu:**
  - `spring-boot-starter-data-jpa` (Hibernate ORM, `open-in-view=false`, HikariCP, JDBC Batching)
  - `spring-boot-starter-data-mongodb` (Spring Data MongoDB, auto-index)
  - `spring-boot-starter-cache` (Cache truy vấn public)
- **Realtime & Email:** Spring WebSocket STOMP (`/ws-chat`), `spring-boot-starter-mail` (gửi mã OTP đặt lại mật khẩu qua SMTP)
- **Thanh toán:** SDK & Webhook **VietQR PayOS** (`vn.payos:payos-java:2.0.1`)

### Web Frontend (SSR)
- **Template Engine:** Thymeleaf 3.0
- **Giao diện:** Tailwind CSS, Google Material Symbols, Responsive Web (Desktop / Tablet / Mobile)
- **Client Script:** Vanilla JavaScript (ES6+), Fetch API, SockJS + STOMP.js

### Cơ Sở Dữ Liệu
- **RDBMS:** Microsoft SQL Server (SQLEXPRESS / SQL Server 2019+)
- **NoSQL:** MongoDB Atlas Cloud hoặc MongoDB Local

---

## ✨ 3. Tính Năng Cốt Lõi

### 👨‍🎓 Học Viên & Khách Vãng Lai
- **Khám phá & Bộ lọc:** Tìm kiếm gia sư theo môn học, cấp lớp, từ khóa, chứng chỉ và học phí; tìm kiếm khóa học theo danh mục, trình độ, giá bán.
- **Danh sách yêu thích (Wishlist):** Lưu/bỏ lưu gia sư và khóa học quan tâm qua API & UI đồng bộ.
- **Xem video dạy thử (Demo / Trial Lesson):** Xem video giới thiệu giảng dạy hoặc bài học thử miễn phí trước khi mua.
- **Weekly Slot Picker (Đặt ca học 1-1):** Chọn khung giờ rảnh trong tuần của gia sư (tối thiểu 30 phút, khớp lịch rảnh & chống trùng lịch).
- **Ký quỹ học phí Escrow:** Học phí được giữ tại sàn sau khi thanh toán (Ví hoặc VietQR PayOS); gia sư chỉ được giải ngân sau khi buổi học kết thúc.
- **Mua & Học khóa học Video:** Thanh toán qua PayOS, ghi danh tự động, theo dõi phần trăm tiến độ từng bài học.
- **Chat Realtime & Thông báo:** Nhắn tin 1-1 với gia sư qua MongoDB + WebSocket STOMP, nhận thông báo trạng thái ca học/khóa học.
- **Tài khoản & Bảo mật:** Đăng ký, đăng nhập, quên mật khẩu OTP qua email SMTP, cập nhật hồ sơ, đổi mật khẩu và tự xóa tài khoản.

### 👩‍🏫 Giảng Viên & Gia Sư (Tutor Portal)
- **Đăng ký & KYC Hồ sơ:** Nộp thông tin chuyên môn, tải lên tệp chứng chỉ/CV (kiểm tra định dạng & magic bytes, bảo vệ quyền truy cập `/uploads/cv/**`).
- **Quản lý Lịch Dạy:** Thiết lập ma trận khung giờ rảnh hàng tuần, định giá theo giờ, khóa/mở slot.
- **Điều phối Ca Học 1-1:** Chấp nhận hoặc từ chối yêu cầu đặt lịch, cập nhật link phòng học (Google Meet/Zoom), hoàn tất ca học sau giờ kết thúc để giải ngân vào ví.
- **Course Studio:** Tạo, chỉnh sửa khóa học, quản lý chương/bài học, gửi kiểm duyệt xuất bản.
- **Ví tiền gia sư:** Theo dõi doanh thu khóa học, lớp học, dạy kèm 1-1 và biến động số dư.

### 🛡️ Quản Trị Viên (Admin Dashboard)
- **Thống kê & Báo cáo:** Tổng quan doanh thu hệ thống, phí sàn, người dùng, khóa học và ca học.
- **Kiểm duyệt KYC & Khóa học:** Phê duyệt hoặc từ chối kèm lý do đối với hồ sơ gia sư và khóa học mới.
- **Quản lý Người dùng & Banner:** Khóa/mở khóa/xóa tài khoản (dọn sạch dữ liệu liên kết SQL + MongoDB), quản lý danh mục và banner trang chủ.
- **Đối soát & Duyệt rút tiền:** Kiểm tra dòng tiền, phê duyệt hoặc từ chối lệnh rút tiền (tự động hoàn số dư ví nếu từ chối).

---

## 📁 4. Cấu Trúc Thư Mục Dự Án

```text
StudyWithMe/
├── src/
│   ├── main/
│   │   ├── java/com/studywithme/
│   │   │   ├── chat/                 # MongoDB Documents (CuocTroChuyenMongo, TinNhanMongo)
│   │   │   ├── config/               # SecurityConfig, WebSocketConfig, PayOSConfig, DataSeeder, MvcConfig
│   │   │   ├── controller/           # 28 Controllers (api/, api/admin/, api/tutor/, auth/, web/)
│   │   │   ├── dto/                  # Request & Response DTOs
│   │   │   ├── entity/               # 23 JPA Entities & enums/
│   │   │   ├── exception/            # GlobalExceptionHandler & custom exceptions
│   │   │   ├── repository/           # 23 JPA Repositories & 2 MongoDB Repositories (mongo/)
│   │   │   ├── security/             # JwtTokenProvider, JwtAuthenticationFilter, UserPrincipal
│   │   │   └── service/              # Service Interfaces & Implementations (impl/)
│   │   └── resources/
│   │       ├── static/               # CSS, JS, Images
│   │       ├── templates/            # Thymeleaf HTML (admin/, tutor/, student/, tutors/, courses/, chat/, ...)
│   │       └── application.properties
│   └── test/java/com/studywithme/    # 24 Test Suites (140 test cases)
├── .env.example                      # Mẫu biến môi trường cục bộ
├── build.gradle                      # Cấu hình Gradle & Dependencies
└── README.md
```

---

## 🚀 5. Hướng Dẫn Cài Đặt & Chạy Ứng Dụng

### 5.1. Yêu Cầu Môi Trường
- **Java Development Kit (JDK):** Phiên bản 21 trở lên.
- **Microsoft SQL Server:** SQL Server 2019/2022 hoặc SQL Server Express (cổng mặc định `1433`).
- **MongoDB:** MongoDB local (`localhost:27017`) hoặc **MongoDB Atlas**.

### 5.2. Cấu Hình Biến Môi Trường (`.env`)
Ứng dụng tự nạp file `.env` ở thư mục gốc (`spring.config.import=optional:file:.env[.properties]`). Tạo file `.env` từ file mẫu [`.env.example`](.env.example):

```powershell
Copy-Item .env.example .env
```

Các nhóm biến chính trong `.env`:
- **SQL Server (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JPA_DDL_AUTO`):** Mặc định dùng Windows Authentication với `mssql-jdbc_auth-13.4.0.x64.dll` (hoặc cấu hình `DB_USERNAME`/`DB_PASSWORD` nếu dùng SQL Login). Ở lần chạy đầu tạo bảng đặt `JPA_DDL_AUTO=update`.
- **MongoDB (`MONGODB_URI`):** Chuỗi kết nối MongoDB Local hoặc Atlas.
- **JWT (`JWT_SECRET`, `JWT_EXPIRATION_MS`):** Chuỗi bí mật tối thiểu 32 byte.
- **PayOS (`PAYOS_CLIENT_ID`, `PAYOS_API_KEY`, `PAYOS_CHECKSUM_KEY`):** Khóa lấy từ kênh thanh toán PayOS.
- **Dữ liệu mẫu (`APP_SEED_SAMPLE_DATA`):** Đặt `true` nếu muốn tự nạp tài khoản và dữ liệu mẫu khi DB trống.
- **SMTP (tùy chọn cho quên mật khẩu OTP):** Cấu hình `spring.mail.*` nếu dùng gửi email thật (khi chưa cấu hình SMTP, hệ thống xử lý ở chế độ log/dev).

*(File `.env` đã được khai báo trong `.gitignore` để không lộ khóa bí mật khi đẩy lên Git.)*

### 5.3. Khởi Chạy & Kiểm Thử

```powershell
# Chạy toàn bộ 24 Test Suites (140 tests)
.\gradlew.bat test

# Đóng gói JAR chạy độc lập
.\gradlew.bat bootJar

# Khởi chạy ứng dụng Spring Boot
.\gradlew.bat bootRun
```

Sau khi khởi động thành công, truy cập: **`http://localhost:8080`**

---

## 🧪 6. Kết Quả Kiểm Thử (Automated Test Report)

Toàn bộ **140 / 140 test cases** thuộc **24 test suites** đều vượt qua (**0 failures, 0 errors, 0 skipped**):

| Test Suite | Nội Dung Kiểm Thử | Số Tests | Kết Quả |
| :--- | :--- | :---: | :---: |
| `AcidTransactionIntegrityIntegrationTest` | Toàn vẹn giao dịch tài chính, rollback số dư, ràng buộc ví | 2 | ✅ PASS |
| `AdminCoreEnhancementsIntegrationTest` | Dashboard KPI, duyệt KYC, khóa tài khoản, báo cáo | 9 | ✅ PASS |
| `AuthValidationLimitsIntegrationTest` | Đăng ký, đăng nhập, giới hạn độ dài, ràng buộc mật khẩu 6–32 ký tự | 11 | ✅ PASS |
| `BecomeTutorIntegrationTest` | Nộp hồ sơ ứng tuyển gia sư, tải lên bằng cấp | 3 | ✅ PASS |
| `ChatMongoIntegrationTest` | Kết nối MongoDB, gửi/nhận tin nhắn, đề xuất ca học 1-1 | 1 | ✅ PASS |
| `CourseModerationIntegrationTest` | Quy trình kiểm duyệt khóa học, từ chối kèm lý do | 6 | ✅ PASS |
| `FileStorageAndUploadTest` | Kiểm tra magic bytes, phân quyền upload theo thư mục | 3 | ✅ PASS |
| `MessengerHubIntegrationTest` | Nhắn tin realtime & điều phối hội thoại | 4 | ✅ PASS |
| `NotificationIntegrationTest` | Trung tâm thông báo, đánh dấu đã đọc | 3 | ✅ PASS |
| `OpenInViewSerializationIntegrationTest` | Kiểm tra serialize JSON khi tắt `open-in-view` | 1 | ✅ PASS |
| `OptimizationVerificationTest` | Tối ưu hóa truy vấn, caching & batching | 4 | ✅ PASS |
| `PaymentPayOsIntegrationTest` | Tạo link VietQR PayOS, webhook & callback đơn hàng / 1-1 | 9 | ✅ PASS |
| `PayoutApprovalIntegrationTest` | Duyệt/từ chối rút tiền ví gia sư, hoàn tiền khi từ chối | 6 | ✅ PASS |
| `PerformanceAndPaginationIntegrationTest` | Phân trang và hiệu năng truy vấn | 2 | ✅ PASS |
| `ProfileAndUserManagementIntegrationTest` | Cập nhật hồ sơ, đổi mật khẩu, làm mới/thu hồi JWT, xóa tài khoản | 8 | ✅ PASS |
| `PublicFlowIntegrationTest` | Trang chủ, tìm kiếm gia sư, xem chi tiết, khóa học công khai | 22 | ✅ PASS |
| `SecurityAuditRegressionTest` | Chống giả mạo `orderCode`, xóa chéo file, đặt lịch 0đ / < 30 phút | 10 | ✅ PASS |
| `StudentCaHocAndPaymentIntegrationTest` | Đặt ca học 1-1, ký quỹ ví/PayOS, hủy ca, đánh giá | 10 | ✅ PASS |
| `StudentLearningIntegrationTest` | Ghi danh khóa học video, lưu tiến độ bài giảng | 2 | ✅ PASS |
| `StudywithmeApiApplicationTests` | Khởi tạo Spring Application Context | 1 | ✅ PASS |
| `TeacherKycIntegrationTest` | Đối soát chứng chỉ KYC, cấp/thu hồi quyền gia sư | 4 | ✅ PASS |
| `TutorCourseStudioIntegrationTest` | Tạo/sửa khóa học, chương/bài học, video demo | 10 | ✅ PASS |
| `Wbs2TutorSlotAndBookingIntegrationTest` | Lịch rảnh tuần, đặt ca 1-1, ký quỹ & giải ngân ví | 7 | ✅ PASS |
| `Wbs6EntitiesIntegrationTest` | Thực thể kép SQL Server JPA & MongoDB Document | 2 | ✅ PASS |
| **TỔNG CỘNG** | **Toàn bộ bộ kiểm thử tự động** | **140 / 140** | **100% PASSED** |

---

## 👥 7. Tài Khoản Mẫu (Khi bật `APP_SEED_SAMPLE_DATA=true`)

Tài khoản Admin mặc định (`admin@studywithme.vn`) được khởi tạo với mật khẩu từ biến `APP_INIT_ADMIN_PASSWORD` (mặc định dev: `Admin@123456`). Khi bật `APP_SEED_SAMPLE_DATA=true`, hệ thống nạp thêm các tài khoản mẫu trong `DataSeeder`:

| Vai trò | Email đăng nhập | Mật khẩu | Chức năng chính |
| :--- | :--- | :---: | :--- |
| **Quản trị viên (Admin)** | `admin@admin.com` | `123456` | Cổng Quản trị (`/admin`) |
| **Gia sư (Giảng viên)** | `tutor@tutor.com` | `123456` | Cổng Giảng viên (`/tutor/dashboard`), Lịch dạy, Ca học, Studio |
| **Học viên (Student)** | `student@studywithme.vn` | `Student@123456` | Đặt lịch 1-1, Mua khóa học, Học video, Chat realtime |

---

## 📜 8. Bản Quyền
Dự án được xây dựng phục vụ Đồ án Tốt nghiệp (ĐATN) chuyên ngành Kỹ thuật Phần mềm / Công nghệ Thông tin.  
**StudyWithMe © 2025 - 2026**.
