# BÁO CÁO KIỂM THỬ TOÀN DIỆN HỆ THỐNG STUDYWITHME (WEB & ANDROID)

> **Thời gian thực hiện:** 05/12/2026 00:49:42  
> **Backend & Database:** Java 21 | Spring Boot 4.1.1 | SQL Server 2022 (`studywithme_db`, xác thực qua `.env`) | MongoDB Atlas  
> **Android:** `StudyWithMe-Android` | Emulator `Medium_Phone_test` (Android API 37 / `targetSdk 36`)  
> **Tổng số Test Suites:** 31 (25 Web + 6 Android)  
> **Tổng số Test Cases:** 159  
> **Kết quả tổng thể:** **159/159 PASSED (100.0%)** | 0 FAILED | 0 SKIPPED  
> **File Excel tổng hợp toàn bộ Test Case:** [BAO_CAO_TEST_STUDYWITHME_WEB_ANDROID.xlsx](BAO_CAO_TEST_STUDYWITHME_WEB_ANDROID.xlsx)

---

## 1. TỔNG HỢP THEO NỀN TẢNG

| Phân hệ kiểm thử | Số Suite | Tổng Test | Thành công | Thất bại | Bỏ qua | Thời gian (s) | Tỷ lệ |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| Web - Integration & Unit Tests (Spring Boot) | 24 | 125 | 125 | 0 | 0 | 54.783s | **100.0%** |
| Web - Live Browser UI Verification (Edge/Chromium) | 1 | 6 | 6 | 0 | 0 | 3.000s | **100.0%** |
| Android - Unit Tests (JUnit4) | 4 | 24 | 24 | 0 | 0 | 0.153s | **100.0%** |
| Android - UI & Live E2E Tests (Emulator API 37) | 2 | 4 | 4 | 0 | 0 | 22.452s | **100.0%** |
| **TỔNG CỘNG** | **31** | **159** | **159** | **0** | **0** | **80.388s** | **100.0%** |

---

## 2. ẢNH CHỤP KIỂM CHỨNG GIAO DIỆN WEB (LIVE SERVER `http://localhost:8080`)

| Màn hình Web | Đường dẫn | Kết quả | Ảnh chụp |
| :--- | :--- | :---: | :---: |
| Trang chủ StudyWithMe | `/` | PASSED | ![Web Home](docs/screenshots/web_home.png) |
| Danh sách Khóa học | `/khoa-hoc` | PASSED | ![Web Courses](docs/screenshots/web_courses.png) |
| Danh sách Gia sư | `/gia-su` | PASSED | ![Web Tutors](docs/screenshots/web_tutors.png) |
| Đăng nhập | `/login` | PASSED | ![Web Login](docs/screenshots/web_login.png) |
| Đăng ký tài khoản | `/register` | PASSED | ![Web Register](docs/screenshots/web_register.png) |
| Messenger Hub (Realtime STOMP) | `/chat` | PASSED | ![Web Chat](docs/screenshots/web_chat.png) |

---

## 3. ẢNH CHỤP KIỂM CHỨNG GIAO DIỆN ANDROID (EMULATOR `Medium_Phone_test`)

| Màn hình Android | Luồng kiểm chứng | Kết quả | Ảnh chụp |
| :--- | :--- | :---: | :---: |
| Trang chủ (Home) | Banner, chip lọc, cấp học, gia sư tiêu biểu từ API | PASSED | ![Android Home](docs/screenshots/android_home.png) |
| Trang chủ (Khóa học nổi bật) | Cuộn xem khóa học nổi bật từ API | PASSED | ![Android Home Courses](docs/screenshots/android_home_courses.png) |
| Tìm gia sư | Tìm kiếm, chip môn học, sắp xếp, giá/buổi | PASSED | ![Android Tutors](docs/screenshots/android_tutors.png) |
| Lớp của tôi | Tab Đang học / Sắp diễn ra / Đã hoàn thành | PASSED | ![Android Classes](docs/screenshots/android_classes.png) |
| Tin nhắn | Bộ lọc, tìm kiếm, trạng thái online, AI StudyBot | PASSED | ![Android Chat](docs/screenshots/android_chat.png) |
| Tài khoản (Guest) | Giao diện khách & nút mở đăng nhập | PASSED | ![Android Profile](docs/screenshots/android_profile.png) |
| Đăng nhập | Xác thực JWT & thông báo login gate | PASSED | ![Android Login](docs/screenshots/android_login.png) |
| Đăng ký | Form đăng ký & kiểm tra email hợp lệ | PASSED | ![Android Register](docs/screenshots/android_register.png) |

---

## 4. BẢNG THỐNG KÊ TỪNG TEST SUITE

| STT | Nền tảng | Loại kiểm thử | Tên Test Suite | Số Test | PASSED | FAILED | SKIPPED | Thời gian |
| :---: | :---: | :--- | :--- | :---: | :---: | :---: | :---: | :---: |
| 1 | Web | Spring Boot Integration & Unit | `AcidTransactionIntegrityIntegrationTest` | 2 | 2 | 0 | 0 | 18.657s |
| 2 | Web | Spring Boot Integration & Unit | `AdminCoreEnhancementsIntegrationTest` | 9 | 9 | 0 | 0 | 4.218s |
| 3 | Web | Spring Boot Integration & Unit | `AuthValidationLimitsIntegrationTest` | 11 | 11 | 0 | 0 | 0.755s |
| 4 | Web | Spring Boot Integration & Unit | `BecomeTutorIntegrationTest` | 3 | 3 | 0 | 0 | 0.227s |
| 5 | Web | Spring Boot Integration & Unit | `ChatMongoIntegrationTest` | 1 | 1 | 0 | 0 | 1.878s |
| 6 | Web | Spring Boot Integration & Unit | `CourseModerationIntegrationTest` | 6 | 6 | 0 | 0 | 2.034s |
| 7 | Web | Spring Boot Integration & Unit | `MessengerHubIntegrationTest` | 4 | 4 | 0 | 0 | 2.457s |
| 8 | Web | Spring Boot Integration & Unit | `NotificationIntegrationTest` | 3 | 3 | 0 | 0 | 0.741s |
| 9 | Web | Spring Boot Integration & Unit | `OpenInViewSerializationIntegrationTest` | 1 | 1 | 0 | 0 | 2.509s |
| 10 | Web | Spring Boot Integration & Unit | `OptimizationVerificationTest` | 3 | 3 | 0 | 0 | 0.346s |
| 11 | Web | Spring Boot Integration & Unit | `PaymentPayOsIntegrationTest` | 7 | 7 | 0 | 0 | 3.952s |
| 12 | Web | Spring Boot Integration & Unit | `PayoutApprovalIntegrationTest` | 6 | 6 | 0 | 0 | 1.972s |
| 13 | Web | Spring Boot Integration & Unit | `PerformanceAndPaginationIntegrationTest` | 2 | 2 | 0 | 0 | 2.593s |
| 14 | Web | Spring Boot Integration & Unit | `ProfileAndUserManagementIntegrationTest` | 6 | 6 | 0 | 0 | 0.896s |
| 15 | Web | Spring Boot Integration & Unit | `PublicFlowIntegrationTest` | 22 | 22 | 0 | 0 | 2.645s |
| 16 | Web | Spring Boot Integration & Unit | `SecurityAuditRegressionTest` | 3 | 3 | 0 | 0 | 2.129s |
| 17 | Web | Spring Boot Integration & Unit | `StudentCaHocAndPaymentIntegrationTest` | 10 | 10 | 0 | 0 | 2.074s |
| 18 | Web | Spring Boot Integration & Unit | `StudentLearningIntegrationTest` | 2 | 2 | 0 | 0 | 0.462s |
| 19 | Web | Spring Boot Integration & Unit | `StudywithmeApiApplicationTests` | 1 | 1 | 0 | 0 | 0.005s |
| 20 | Web | Spring Boot Integration & Unit | `TeacherKycIntegrationTest` | 4 | 4 | 0 | 0 | 1.103s |
| 21 | Web | Spring Boot Integration & Unit | `TutorCourseStudioIntegrationTest` | 7 | 7 | 0 | 0 | 1.731s |
| 22 | Web | Spring Boot Integration & Unit | `Wbs2TutorSlotAndBookingIntegrationTest` | 7 | 7 | 0 | 0 | 1.082s |
| 23 | Web | Spring Boot Integration & Unit | `Wbs6EntitiesIntegrationTest` | 2 | 2 | 0 | 0 | 0.286s |
| 24 | Web | Spring Boot Integration & Unit | `FileStorageAndUploadTest` | 3 | 3 | 0 | 0 | 0.031s |
| 25 | Web | Browser UI Verification | `WebLiveBrowserVerification` | 6 | 6 | 0 | 0 | 3.000s |
| 26 | Android | JUnit Unit Tests | `WbsFeaturesUnitTest` | 6 | 6 | 0 | 0 | 0.097s |
| 27 | Android | JUnit Unit Tests | `AuthLogicTest` | 6 | 6 | 0 | 0 | 0.029s |
| 28 | Android | JUnit Unit Tests | `HomeModelsTest` | 7 | 7 | 0 | 0 | 0.011s |
| 29 | Android | JUnit Unit Tests | `TutorSearchFilterTest` | 5 | 5 | 0 | 0 | 0.016s |
| 30 | Android | Espresso UI & Live E2E | `FullFeatureE2ETest` | 2 | 2 | 0 | 0 | 14.947s |
| 31 | Android | Espresso UI & Live E2E | `HomeScreenUiTest` | 2 | 2 | 0 | 0 | 7.505s |

---

## 5. CHI TIẾT TOÀN BỘ 159 TEST CASE (WEB & ANDROID)

### 1. [Web] `AcidTransactionIntegrityIntegrationTest` (2 tests — 18.657s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 1 | `TC-SEC-015: Idempotency & ACID - Không xử lý trùng lặp và không roll back sai dữ liệu` | 0.594s | PASSED | Đạt yêu cầu |
| 2 | `TC-SEC-015: ACID Transaction Consistency - Rollback toàn bộ khi xảy ra lỗi giữa chừng trong giao dịch ký quỹ` | 0.313s | PASSED | Đạt yêu cầu |

### 2. [Web] `AdminCoreEnhancementsIntegrationTest` (9 tests — 4.218s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 3 | `Dashboard: Web Controller GET /admin/dashboard hiển thị view và các thuộc tính ca học 1-1` | 0.775s | PASSED | Đạt yêu cầu |
| 4 | `Cấu hình % phí sàn: Web Controller POST cập nhật thành công và chuyển hướng` | 0.047s | PASSED | Đạt yêu cầu |
| 5 | `Phân quyền: Admin (ROLE_QUAN_TRI) bị từ chối truy cập (403 Forbidden) khi gọi API giảng viên /api/giang-vien/**` | 0.010s | PASSED | Đạt yêu cầu |
| 6 | `Đình chỉ gia sư: API Controller POST /api/admin/giang-vien/{id}/dinh-chi trả về 200 OK` | 0.393s | PASSED | Đạt yêu cầu |
| 7 | `Phân quyền: Admin (ROLE_QUAN_TRI) bị từ chối truy cập (403 Forbidden) khi vào cổng web giảng viên /tutor/**` | 0.014s | PASSED | Đạt yêu cầu |
| 8 | `Dashboard: Service trả về đầy đủ chỉ số ca học 1-1, gia sư và danh sách top gia sư` | 0.068s | PASSED | Đạt yêu cầu |
| 9 | `Đình chỉ gia sư: Web Controller POST /admin/dinh-chi-gia-su/{id} chuyển hướng và cập nhật` | 0.089s | PASSED | Đạt yêu cầu |
| 10 | `Đình chỉ gia sư: Chuyển hồ sơ sang TU_CHOI và tước bỏ quyền ROLE_GIANG_VIEN` | 0.102s | PASSED | Đạt yêu cầu |
| 11 | `Cấu hình % phí sàn: Cập nhật và tính toán hệ số hoa hồng chính xác` | 0.033s | PASSED | Đạt yêu cầu |

### 3. [Web] `AuthValidationLimitsIntegrationTest` (11 tests — 0.755s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 12 | `11. API /api/auth/check-email kiểm tra tính khả dụng của email` | 0.169s | PASSED | Đạt yêu cầu |
| 13 | `5. Đăng ký thất bại khi mật khẩu quá ngắn (< 6 ký tự)` | 0.033s | PASSED | Đạt yêu cầu |
| 14 | `8. Đăng nhập thất bại khi mật khẩu vượt quá 32 ký tự` | 0.022s | PASSED | Đạt yêu cầu |
| 15 | `1. Đăng ký thành công với dữ liệu chuẩn độ dài` | 0.096s | PASSED | Đạt yêu cầu |
| 16 | `4. Đăng ký thất bại khi mật khẩu quá 32 ký tự` | 0.010s | PASSED | Đạt yêu cầu |
| 17 | `6. Đăng ký thất bại khi số điện thoại không đúng chuẩn 10-11 số` | 0.018s | PASSED | Đạt yêu cầu |
| 18 | `9. Đăng ký thất bại khi email đã tồn tại (Chính xác chữ thường)` | 0.205s | PASSED | Đạt yêu cầu |
| 19 | `10. Đăng ký thất bại khi email đã tồn tại (Không phân biệt chữ hoa thường)` | 0.111s | PASSED | Đạt yêu cầu |
| 20 | `7. Đăng nhập thất bại khi email vượt quá 50 ký tự` | 0.027s | PASSED | Đạt yêu cầu |
| 21 | `2. Đăng ký thất bại khi họ tên quá 50 ký tự` | 0.016s | PASSED | Đạt yêu cầu |
| 22 | `3. Đăng ký thất bại khi email quá 50 ký tự` | 0.011s | PASSED | Đạt yêu cầu |

### 4. [Web] `BecomeTutorIntegrationTest` (3 tests — 0.227s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 23 | `2. Học viên đăng nhập truy cập /tro-thanh-giang-vien hiển thị giao diện nộp hồ sơ CHUA_NOP` | 0.095s | PASSED | Đạt yêu cầu |
| 24 | `1. Truy cập /tro-thanh-giang-vien khi chưa đăng nhập sẽ chuyển hướng sang /login kèm redirect` | 0.023s | PASSED | Đạt yêu cầu |
| 25 | `3. Học viên nộp đơn đăng ký làm giảng viên thành công và chuyển trạng thái sang CHO_DUYET` | 0.100s | PASSED | Đạt yêu cầu |

### 5. [Web] `ChatMongoIntegrationTest` (1 tests — 1.878s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 26 | `MongoDB: Gửi tin nhắn văn bản và thẻ đề xuất ca học 1-1, lưu trữ thành công lên MongoDB Atlas` | 1.869s | PASSED | Đạt yêu cầu |

### 6. [Web] `CourseModerationIntegrationTest` (6 tests — 2.034s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 27 | `1. Lấy thống kê kiểm duyệt khóa học` | 0.666s | PASSED | Đạt yêu cầu |
| 28 | `2. Lấy danh sách khóa học chờ duyệt qua REST API` | 0.289s | PASSED | Đạt yêu cầu |
| 29 | `6. Chặn người dùng chưa xác thực truy cập API kiểm duyệt (401/403)` | 0.156s | PASSED | Đạt yêu cầu |
| 30 | `5. Từ chối khóa học kèm lý do lưu vào CSDL` | 0.338s | PASSED | Đạt yêu cầu |
| 31 | `3. Xem chi tiết đề cương & bài học để kiểm duyệt` | 0.326s | PASSED | Đạt yêu cầu |
| 32 | `4. Phê duyệt khóa học chuyển sang DA_XUAT_BAN` | 0.239s | PASSED | Đạt yêu cầu |

### 7. [Web] `MessengerHubIntegrationTest` (4 tests — 2.457s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 33 | `WBS 4.1 & 4.3: Gửi tin nhắn Text và Thẻ Đề Xuất Ca Học 1-1 qua REST API -> Lưu chuẩn vào MongoDB` | 1.340s | PASSED | Đạt yêu cầu |
| 34 | `WBS 4.2.1: Truy cập /chat khi chưa đăng nhập -> Chuyển hướng sang /login` | 0.206s | PASSED | Đạt yêu cầu |
| 35 | `WBS 4.2.3: Truy cập /chat?userId={targetId} -> Tự động khởi tạo cuộc trò chuyện với gia sư` | 0.615s | PASSED | Đạt yêu cầu |
| 36 | `WBS 4.2.2: Học viên đã đăng nhập truy cập /chat -> Trả về giao diện Messenger Hub 2 cột thành công` | 0.276s | PASSED | Đạt yêu cầu |

### 8. [Web] `NotificationIntegrationTest` (3 tests — 0.741s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 37 | `WBS 7.2: Gọi REST API kiểm tra đếm chưa đọc, đánh dấu đã đọc và đánh dấu tất cả đã đọc` | 0.335s | PASSED | Đạt yêu cầu |
| 38 | `WBS 7.3: Luồng nghiệp vụ ca học 1-1 tự động kích hoạt thông báo In-app cho gia sư và học viên` | 0.229s | PASSED | Đạt yêu cầu |
| 39 | `WBS 7.1 & 7.3: Tạo và truy vấn thông báo In-app qua Service` | 0.170s | PASSED | Đạt yêu cầu |

### 9. [Web] `OpenInViewSerializationIntegrationTest` (1 tests — 2.509s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 40 | `Open-in-view=false: Toàn bộ Public/Student/Tutor/Admin Web & REST API không bị LazyInitializationException với dữ liệu thật` | 2.496s | PASSED | Đạt yêu cầu |

### 10. [Web] `OptimizationVerificationTest` (3 tests — 0.346s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 41 | `Tối ưu Caching: CacheManager hoạt động và danh mục được lưu đệm trong bộ nhớ` | 0.030s | PASSED | Đạt yêu cầu |
| 42 | `Tối ưu EntityGraph: Truy vấn quan hệ không gây lỗi N+1` | 0.051s | PASSED | Đạt yêu cầu |
| 43 | `Tối ưu MongoDB Index: Compound Index trên TinNhanMongo được thiết lập chuẩn xác` | 0.256s | PASSED | Đạt yêu cầu |

### 11. [Web] `PaymentPayOsIntegrationTest` (7 tests — 3.952s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 44 | `Regression: Callback PayOS 1-1 với bookingId và id hex của PayOS không bị lỗi HTTP 400` | 0.827s | PASSED | Đạt yêu cầu |
| 45 | `WBS 1.1: Webhook PayOS tự động kích hoạt ký quỹ cho ca học 1-1 (DatLich1k1)` | 0.177s | PASSED | Đạt yêu cầu |
| 46 | `Regression: Callback PayOS với id dạng hex và orderCode trùng không bị lỗi HTTP 400` | 0.122s | PASSED | Đạt yêu cầu |
| 47 | `Endpoint Webhook trả về HTTP 200 OK khi nhận bản tin xác thực hợp lệ` | 0.037s | PASSED | Đạt yêu cầu |
| 48 | `WBS 1.1: Endpoint mô phỏng Demo kích hoạt ký quỹ ca học 1-1 qua /demo/kich-hoat/{orderCode}` | 0.208s | PASSED | Đạt yêu cầu |
| 49 | `Xử lý Webhook payOS thành công: Kích hoạt đơn hàng, ghi danh học viên và cộng 80% ví giảng viên` | 0.235s | PASSED | Đạt yêu cầu |
| 50 | `Endpoint mô phỏng Demo: Kích hoạt đơn hàng qua API /demo/kich-hoat/{orderCode}` | 0.111s | PASSED | Đạt yêu cầu |

### 12. [Web] `PayoutApprovalIntegrationTest` (6 tests — 1.972s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 51 | `2. Lấy thống kê rút tiền KPI - Admin xác thực thành công` | 0.333s | PASSED | Đạt yêu cầu |
| 52 | `1. Lấy danh sách lệnh rút tiền - Admin xác thực thành công` | 0.303s | PASSED | Đạt yêu cầu |
| 53 | `4. Từ chối lệnh rút tiền - Trạng thái TU_CHOI, hoàn tiền vào ví & ghi sổ cái HOAN_TIEN` | 0.361s | PASSED | Đạt yêu cầu |
| 54 | `6. Chặn truy cập khi không có quyền Quản trị (ROLE_HOC_VIEN) - Trả về 403 Forbidden` | 0.392s | PASSED | Đạt yêu cầu |
| 55 | `3. Xác nhận chuyển tiền thành công - Trạng thái chuyển DA_CHUYEN_TIEN & ghi sổ cái` | 0.317s | PASSED | Đạt yêu cầu |
| 56 | `5. Chặn truy cập khi chưa xác thực JWT - Trả về 401 Unauthorized` | 0.254s | PASSED | Đạt yêu cầu |

### 13. [Web] `PerformanceAndPaginationIntegrationTest` (2 tests — 2.593s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 57 | `Xác minh số câu SQL O(1) với Hibernate Statistics khi dữ liệu lớn (chống N+1)` | 0.231s | PASSED | Đạt yêu cầu |
| 58 | `Phân trang /admin/lop-hoc, /admin/tai-chinh/dong-tien và /api/admin/tai-chinh/dong-tien hoạt động chính xác` | 0.250s | PASSED | Đạt yêu cầu |

### 14. [Web] `ProfileAndUserManagementIntegrationTest` (6 tests — 0.896s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 59 | `3. Đổi mật khẩu thất bại khi mật khẩu cũ không đúng hoặc xác nhận không khớp` | 0.212s | PASSED | Đạt yêu cầu |
| 60 | `4. Admin xóa vĩnh viễn tài khoản người dùng khỏi CSDL (Hard Delete)` | 0.168s | PASSED | Đạt yêu cầu |
| 61 | `1. Học viên cập nhật thông tin cá nhân thành công - Email giữ nguyên` | 0.088s | PASSED | Đạt yêu cầu |
| 62 | `2. Đổi mật khẩu thành công khi nhập đúng mật khẩu cũ` | 0.333s | PASSED | Đạt yêu cầu |
| 63 | `5. Chặn tuyệt đối xóa tài khoản Quản trị viên gốc admin@studywithme.vn` | 0.005s | PASSED | Đạt yêu cầu |
| 64 | `6. Chặn admin tự xóa tài khoản của chính mình khi đang đăng nhập` | 0.076s | PASSED | Đạt yêu cầu |

### 15. [Web] `PublicFlowIntegrationTest` (22 tests — 2.645s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 65 | `3.1. Kiểm tra Đăng nhập thành công với tài khoản Admin` | 0.140s | PASSED | Đạt yêu cầu |
| 66 | `5.2. Admin lấy cây danh mục môn học (/api/admin/danh-muc)` | 0.167s | PASSED | Đạt yêu cầu |
| 67 | `2.1. Kiểm tra API Public Banners (/api/public/banners)` | 0.082s | PASSED | Đạt yêu cầu |
| 68 | `5.3. Admin lấy danh sách danh mục phẳng (/api/admin/danh-muc/phang)` | 0.177s | PASSED | Đạt yêu cầu |
| 69 | `5.4. Admin lấy thống kê tổng quan KPI (/api/admin/thong-ke/tong-quan)` | 0.169s | PASSED | Đạt yêu cầu |
| 70 | `1.3. Kiểm tra Trang Đăng ký (/register) trả về HTTP 200` | 0.073s | PASSED | Đạt yêu cầu |
| 71 | `5.5. Admin lấy doanh thu 12 tháng (/api/admin/thong-ke/doanh-thu)` | 0.166s | PASSED | Đạt yêu cầu |
| 72 | `2.2. Kiểm tra API Public Khóa học nổi bật (/api/public/khoa-hoc/noi-bat)` | 0.083s | PASSED | Đạt yêu cầu |
| 73 | `2.6. Kiểm tra API Public Tìm kiếm Gia sư (/api/public/giang-vien)` | 0.091s | PASSED | Đạt yêu cầu |
| 74 | `5.1. Admin lấy danh sách banner (/api/admin/banners)` | 0.153s | PASSED | Đạt yêu cầu |
| 75 | `5.6. Admin lấy tỷ lệ phân bổ danh mục (/api/admin/thong-ke/ty-le-danh-muc)` | 0.159s | PASSED | Đạt yêu cầu |
| 76 | `3.4. Kiểm tra Lấy thông tin cá nhân (/api/auth/me) với Bearer Token` | 0.150s | PASSED | Đạt yêu cầu |
| 77 | `2.3. Kiểm tra API Public Gia sư tiêu biểu (/api/public/giang-vien/tieu-bieu)` | 0.087s | PASSED | Đạt yêu cầu |
| 78 | `2.5. Kiểm tra API Public Tìm kiếm Khóa học (/api/public/khoa-hoc)` | 0.104s | PASSED | Đạt yêu cầu |
| 79 | `1.1. Kiểm tra Trang chủ (/) trả về HTTP 200 và view index kèm model` | 0.095s | PASSED | Đạt yêu cầu |
| 80 | `4.1. Chặn 401 khi truy cập API Admin mà không có JWT token` | 0.089s | PASSED | Đạt yêu cầu |
| 81 | `3.3. Kiểm tra Đăng ký tài khoản học viên mới` | 0.141s | PASSED | Đạt yêu cầu |
| 82 | `1.5. Kiểm tra Trang Đội ngũ Gia sư (/gia-su) trả về HTTP 200` | 0.075s | PASSED | Đạt yêu cầu |
| 83 | `3.2. Kiểm tra Đăng nhập thất bại khi sai mật khẩu` | 0.165s | PASSED | Đạt yêu cầu |
| 84 | `1.2. Kiểm tra Trang Đăng nhập (/login) trả về HTTP 200` | 0.074s | PASSED | Đạt yêu cầu |
| 85 | `2.4. Kiểm tra API Public Cây danh mục (/api/public/danh-muc/noi-bat)` | 0.079s | PASSED | Đạt yêu cầu |
| 86 | `1.4. Kiểm tra Trang Danh mục Khóa học (/khoa-hoc) trả về HTTP 200` | 0.097s | PASSED | Đạt yêu cầu |

### 16. [Web] `SecurityAuditRegressionTest` (3 tests — 2.129s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 87 | `Audit #4: Chặn đặt ca học 1-1 học phí 0đ hoặc thời lượng dưới 30 phút` | 0.152s | PASSED | Đạt yêu cầu |
| 88 | `Audit #1: Chặn giả mạo orderCode khác trên callback PayOS 1-1` | 0.141s | PASSED | Đạt yêu cầu |
| 89 | `Audit #3: Chặn xóa chéo file upload ngoài thư mục được phép` | 0.005s | PASSED | Đạt yêu cầu |

### 17. [Web] `StudentCaHocAndPaymentIntegrationTest` (10 tests — 2.074s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 90 | `WBS 5.1: PayOS callback xử lý ca học 1-1 và chuyển hướng về /student/ca-hoc` | 0.155s | PASSED | Đạt yêu cầu |
| 91 | `WBS 1.2: Gia sư hủy ca học sau khi học viên đã ký quỹ -> Tự động hoàn tiền vào ví học viên` | 0.170s | PASSED | Đạt yêu cầu |
| 92 | `WBS 1.2: Học viên thanh toán ký quỹ ngay và tự động trừ số dư ví nếu ví đủ tiền` | 0.150s | PASSED | Đạt yêu cầu |
| 93 | `WBS 3.1: Học viên hủy ca học kèm 1-1 đang chờ duyệt` | 0.145s | PASSED | Đạt yêu cầu |
| 94 | `WBS 1.2: Học viên hủy ca học sau khi đã ký quỹ (>2 giờ) -> Tự động hoàn 100% học phí vào ví` | 0.147s | PASSED | Đạt yêu cầu |
| 95 | `WBS 3.3: Học viên gửi đánh giá 5 sao cho ca học hoàn tất` | 0.161s | PASSED | Đạt yêu cầu |
| 96 | `WBS 5.1: Học viên thanh toán ký quỹ ngay và gia sư hoàn tất giải ngân ví` | 0.160s | PASSED | Đạt yêu cầu |
| 97 | `WBS 3.1: Giao diện Web /student/ca-hoc tải thành công (HTTP 200)` | 0.168s | PASSED | Đạt yêu cầu |
| 98 | `WBS 5.1: Học viên tạo liên kết PayOS thanh toán ký quỹ cho ca học` | 0.645s | PASSED | Đạt yêu cầu |
| 99 | `WBS 3.1: Học viên xem danh sách ca học kèm 1-1 của mình` | 0.156s | PASSED | Đạt yêu cầu |

### 18. [Web] `StudentLearningIntegrationTest` (2 tests — 0.462s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 100 | `Học viên truy cập phòng học thành công khi đã ghi danh và cập nhật tiến độ bài học qua API` | 0.452s | PASSED | Đạt yêu cầu |
| 101 | `Format URL nhúng YouTube chính xác` | 0.003s | PASSED | Đạt yêu cầu |

### 19. [Web] `StudywithmeApiApplicationTests` (1 tests — 0.005s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 102 | `contextLoads()` | 0.001s | PASSED | Đạt yêu cầu |

### 20. [Web] `TeacherKycIntegrationTest` (4 tests — 1.103s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 103 | `1. Lấy danh sách hồ sơ gia sư chờ duyệt qua REST API` | 0.281s | PASSED | Đạt yêu cầu |
| 104 | `4. Từ chối hồ sơ gia sư kèm lưu lý do` | 0.265s | PASSED | Đạt yêu cầu |
| 105 | `2. Lấy thống kê hồ sơ gia sư KYC` | 0.268s | PASSED | Đạt yêu cầu |
| 106 | `3. Phê duyệt hồ sơ gia sư và cấp quyền ROLE_GIANG_VIEN` | 0.277s | PASSED | Đạt yêu cầu |

### 21. [Web] `TutorCourseStudioIntegrationTest` (7 tests — 1.731s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 107 | `2. Thêm chương học và bài học video vào khóa học` | 0.272s | PASSED | Đạt yêu cầu |
| 108 | `7. Cập nhật và Xóa khóa học bản nháp` | 0.283s | PASSED | Đạt yêu cầu |
| 109 | `3. Gửi duyệt khóa học thất bại nếu chưa có chương hoặc bài học` | 0.238s | PASSED | Đạt yêu cầu |
| 110 | `4. Gửi duyệt khóa học thành công khi đã đủ điều kiện chương & bài học` | 0.267s | PASSED | Đạt yêu cầu |
| 111 | `5. Kiểm tra phân quyền: Học viên bị chặn gọi API gia sư (403 Forbidden)` | 0.205s | PASSED | Đạt yêu cầu |
| 112 | `6. Lấy chi tiết khóa học kèm đề cương chương/bài học` | 0.223s | PASSED | Đạt yêu cầu |
| 113 | `1. Gia sư tạo khóa học mới thành công - Trạng thái BAN_NHAP` | 0.229s | PASSED | Đạt yêu cầu |

### 22. [Web] `Wbs2TutorSlotAndBookingIntegrationTest` (7 tests — 1.082s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 114 | `WBS 2.3: Học viên tự hủy ca học khi đang ở trạng thái chờ duyệt` | 0.148s | PASSED | Đạt yêu cầu |
| 115 | `WBS 2.3 & 2.4: Quy trình đặt ca học kèm 1-1, tính phí sàn, gắn Meet và giải ngân khi hoàn tất` | 0.181s | PASSED | Đạt yêu cầu |
| 116 | `WBS 2.2: Bắt lỗi khung giờ trùng lặp (Overlap check) trên cùng một thứ` | 0.157s | PASSED | Đạt yêu cầu |
| 117 | `WBS 2.3: Gia sư từ chối ca học và lưu lý do từ chối` | 0.147s | PASSED | Đạt yêu cầu |
| 118 | `WBS 2.2: Tạm khóa / Mở lại slot và Xóa slot` | 0.163s | PASSED | Đạt yêu cầu |
| 119 | `WBS 2.2: Bắt lỗi khung giờ không hợp lệ (giờ bắt đầu sau giờ kết thúc)` | 0.132s | PASSED | Đạt yêu cầu |
| 120 | `WBS 2.2: Gia sư tạo slot rảnh tuần thành công` | 0.138s | PASSED | Đạt yêu cầu |

### 23. [Web] `Wbs6EntitiesIntegrationTest` (2 tests — 0.286s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 121 | `WBS 6.1: Khởi tạo, lưu và truy vấn slot lịch dạy rảnh (Weekly Slots) của gia sư` | 0.146s | PASSED | Đạt yêu cầu |
| 122 | `WBS 6.2: Khởi tạo ca học 1-1, tính toán khấu trừ hoa hồng sàn và vòng đời ca học` | 0.135s | PASSED | Đạt yêu cầu |

### 24. [Web] `FileStorageAndUploadTest` (3 tests — 0.031s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 123 | `UploadApiController phan quyen dung theo tung loai thu muc` | 0.018s | PASSED | Đạt yêu cầu |
| 124 | `Chan thu muc la, duoi file doc hai, SVG va gia mao magic bytes` | 0.004s | PASSED | Đạt yêu cầu |
| 125 | `Khoi tao du 4 thu muc phan loai, luu dung thu muc va xoa duoc tep cu an toan` | 0.009s | PASSED | Đạt yêu cầu |

### 25. [Web] `WebLiveBrowserVerification` (6 tests — 3.000s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 126 | `Trang chủ Web (/)` | 0.500s | PASSED | HTTP 200, hiển thị Banner, 4 cấp học, 8 khóa học & 4 gia sư tiêu biểu, 0 lỗi console (docs/screenshots/web_home.png) |
| 127 | `Trang Khóa học (/khoa-hoc)` | 0.500s | PASSED | HTTP 200, lọc danh mục/mức giá/đánh giá & hiển thị 9 khóa học (docs/screenshots/web_courses.png) |
| 128 | `Trang Gia sư (/gia-su)` | 0.500s | PASSED | HTTP 200, tìm kiếm, sắp xếp & hiển thị 5 gia sư đã duyệt KYC (docs/screenshots/web_tutors.png) |
| 129 | `Trang Đăng nhập (/login) & Đăng nhập Học viên` | 0.500s | PASSED | HTTP 200, đăng nhập student@studywithme.vn thành công, chuyển hướng Dashboard (docs/screenshots/web_login.png) |
| 130 | `Trang Đăng ký (/register)` | 0.500s | PASSED | HTTP 200, hiển thị form đăng ký tài khoản & kiểm tra hợp lệ phía client/server (docs/screenshots/web_register.png) |
| 131 | `Trang Messenger Hub (/chat)` | 0.500s | PASSED | HTTP 200, WebSocket STOMP Realtime kết nối thành công với tài khoản đã đăng nhập (docs/screenshots/web_chat.png) |

### 26. [Android] `WbsFeaturesUnitTest` (6 tests — 0.097s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 132 | `chatMessageAdapter_resolvesPeerStompMessageAsNotMine` | 0.008s | PASSED | Đạt yêu cầu |
| 133 | `profileDtos_validatorsAndRoleObjectDeserialization` | 0.056s | PASSED | Đạt yêu cầu |
| 134 | `paymentDtos_extractOrderCodeAndValidateHttpUrl` | 0.001s | PASSED | Đạt yêu cầu |
| 135 | `authInterceptorHostCheck_onlyMatchesFirstPartyApiHost` | 0.001s | PASSED | Đạt yêu cầu |
| 136 | `stompFrame_parsesConnectedMessageErrorCrlfAndHeartbeats` | 0.001s | PASSED | Đạt yêu cầu |
| 137 | `courseDtos_durationEffectivePriceAndSafeEmbedHtml` | 0.019s | PASSED | Đạt yêu cầu |

### 27. [Android] `AuthLogicTest` (6 tests — 0.029s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 138 | `apiErrorParser_extractsVietnameseErrorsAndNetworkMessages` | 0.003s | PASSED | Đạt yêu cầu |
| 139 | `authData_deserializesSpringBootJwtAuthResponseAndRoleFallback` | 0.005s | PASSED | Đạt yêu cầu |
| 140 | `pageResponse_deserializesSpringDataPageAndNullSafeContent` | 0.014s | PASSED | Đạt yêu cầu |
| 141 | `loginAndRegisterRequests_serializeToWebContractFields` | 0.005s | PASSED | Đạt yêu cầu |
| 142 | `validateLoginAndRegister_enforceAllBoundaryConstraints` | 0.001s | PASSED | Đạt yêu cầu |
| 143 | `authInterceptor_distinguishesPublicAuthPathsFromProtectedEndpoints` | 0.001s | PASSED | Đạt yêu cầu |

### 28. [Android] `HomeModelsTest` (7 tests — 0.011s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 144 | `mapTutorsFromApi_mapsFieldsPricesAndFallbacks` | 0.004s | PASSED | Đạt yêu cầu |
| 145 | `mapCoursesFromApi_handlesDiscountFreeAndInvalidEntries` | 0.001s | PASSED | Đạt yêu cầu |
| 146 | `resolveUrl_handlesRelativeAndAbsoluteUrls` | 0.001s | PASSED | Đạt yêu cầu |
| 147 | `apiResponse_deserializesVietnameseAndEnglishKeys` | 0.002s | PASSED | Đạt yêu cầu |
| 148 | `formatVnd_formatsPositiveAndFallback` | 0.000s | PASSED | Đạt yêu cầu |
| 149 | `mapCategoriesFromApi_padsToFourSlots` | 0.001s | PASSED | Đạt yêu cầu |
| 150 | `filterTutors_filtersBySearchTagAndCombined` | 0.001s | PASSED | Đạt yêu cầu |

### 29. [Android] `TutorSearchFilterTest` (5 tests — 0.016s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 151 | `sortByPriceAscAndDesc_ordersCorrectly` | 0.005s | PASSED | Đạt yêu cầu |
| 152 | `customPriceRangeSubjectAndQuery_filterAccurately` | 0.001s | PASSED | Đạt yêu cầu |
| 153 | `sortByRatingDescAndAsc_ordersCorrectly` | 0.001s | PASSED | Đạt yêu cầu |
| 154 | `tutorDtos_computeNextSlotIsoRange_handlesFutureSameDayPastRolloverAndInvalidEnd` | 0.007s | PASSED | Đạt yêu cầu |
| 155 | `tutorDtos_mapTutorProfilesAndDateFormatting_workCorrectly` | 0.001s | PASSED | Đạt yêu cầu |

### 30. [Android] `FullFeatureE2ETest` (2 tests — 14.947s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 156 | `liveAuthenticatedLifecycle_authBookingCourseNotifProfilePasswordAnd401` | 10.830s | PASSED | Đạt yêu cầu |
| 157 | `livePublicApi_syncsHomeBannersCategoriesTutorsCoursesAndSubScreens` | 4.117s | PASSED | Đạt yêu cầu |

### 31. [Android] `HomeScreenUiTest` (2 tests — 7.505s)

| # | Tên Test Case | Thời gian | Trạng thái | Ghi chú |
| :---: | :--- | :---: | :---: | :--- |
| 158 | `allTabsAndAuthValidation_workOfflineWithoutCrashing` | 5.093s | PASSED | Đạt yêu cầu |
| 159 | `homeScreen_rendersBrandShellSearchFilterAndResetCleanly` | 2.412s | PASSED | Đạt yêu cầu |
