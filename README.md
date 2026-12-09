# Hệ thống học tập HNUE

Bản bàn giao nhóm: Android Java/XML + API Python + SQL Server. Có 37 màn XML, hai vai trò sinh viên/admin. Đây là phiên bản phát triển cục bộ, chưa phải hệ thống được nhà trường xác thực hoặc bản triển khai Internet.

## Chạy trên máy mới (Windows)

Cần cài **Android Studio tương thích AGP 9.4.1, Android SDK 37, JDK 25**, **Python 3.11+** (khuyến nghị3.13), **SQL Server Express** và **ODBC Driver 18 for SQL Server**. SQL Server Management Studio chỉ là công cụ xem dữ liệu; máy còn phải có Database Engine đang chạy. Cấu hình SQL mặc định `.\SQLEXPRESS`, Windows Authentication, database `HNUE_Learning`; tài khoản Windows cần quyền tạo database ở lần đầu.

1. Tải/extract mã nguồn, mở thư mục chứa `settings.gradle.kts` trong Android Studio. Đợi Gradle Sync và cài SDK/JDK được yêu cầu. `local.properties` được Android Studio tạo riêng cho mỗi máy, không chia sẻ file từ máy khác.
2. Mở emulator trong Android Studio. Mở PowerShell tại thư mục gốc dự án, chạy:

   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File .\start.ps1 -Seed
   ```

   Script tạo `backend/.venv`, cài `requirements.txt`, khởi tạo schema/danh mục/hồ sơ, nối cổng ADB và chạy API. **Giữ Terminal mở**. `-Seed` chỉ dành cho phát triển trên máy cá nhân; không dùng tài khoản chung khi đưa hệ thống lên mạng.
3. Bấm **Run app** trong Android Studio. Hoặc build từ Terminal sau khi SDK/JDK sẵn sàng:

   ```powershell
   .\gradlew.bat :app:assembleDebug
   ```

4. Đăng nhập bằng một trong các tài khoản khởi tạo:

   | Tài khoản | Mật khẩu | Vai trò / dữ liệu |
   |---|---|---|
   | admin | admin123 | Quản trị viên |
   | sv01 | sv01 | Trần Quốc Huy · K73 ·50 tín chỉ · GPA4=3.18 |
   | sv50 | sv50 | Nguyễn Minh Anh · K73 ·50 tín chỉ |

Danh mục75học phần dựa trên CTĐT công khai FIT HNUE. Hồ sơ và điểm là dữ liệu tự tạo để phát triển, **không phải hồ sơ sinh viên được trường xác thực**. Khởi tạo lại không đặt lại mật khẩu hoặc ghi đè điểm/tài khoản đã có. Vì vậy, nếu database cũ đã đổi mật khẩu, dùng mật khẩu hiện tại; `-Seed` không khôi phục mật khẩu mặc định.

### Máy có tên SQL instance khác

```powershell
.\start.ps1 -Seed -SqlServer '.\TEN_INSTANCE' -Database HNUE_Learning
```

Có nhiều emulator/điện thoại: thêm `-Device SERIAL` (xem bằng `adb devices`). Nếu Python chưa có trong PATH, thêm `-PythonExecutable 'C:\duong-dan\python.exe'`. `-SetupOnly` chỉ khởi tạo rồi dừng, `-NoAdb` bỏ bước nối Android. Chạy `-Initialize` thay `-Seed` để cấp mật khẩu admin ban đầu riêng, không tạo các hồ sơ phát triển.

### Những lần chạy sau

```powershell
.\start.ps1
```

Nếu emulator khởi động lại hoặc ADB mất kết nối:

```powershell
.\tools\connect-device.ps1
```

App gọi `http://127.0.0.1:8765/api`; `adb reverse` đưa cổng này về backend trên máy tính. Nút Run chỉ chạy Android, không tự bật Python API. Khi báo Chưa kết nối máy chủ: kiểm tra Terminal backend, SQL Server và chạy lại script nối thiết bị. Máy khác chạy backend riêng với SQL riêng; không phụ thuộc máy người viết mã.

## Phạm vi hiện có

- Sinh viên: tài khoản trường cấp, đổi mật khẩu, hồ sơ; tra cứu mã/tên không dấu, nhóm môn, trạng thái đạt; lịch sử tìm kiếm riêng trên thiết bị; bảng điểm/thành phần/GPA; thông báo có badge và tự đánh dấu đọc; yêu cầu hỗ trợ/đánh giá phản hồi.
- Admin: thống kê, cấp/khóa/mở/reset tài khoản, quản lý học phần/điểm, thông báo, hỗ trợ, xem xét lộ trình SQL, thiết lập học vụ và nhật ký thao tác.
- **Lộ trình sinh viên hiện là frontend tương tác**: tạo/sửa/xóa, thêm/xóa/chuyển kỳ môn bằng bộ nhớ phiên. Mục đề xuất AI là các phương án ví dụ, chưa gọi mô hình/AI hoặc đồng bộ SQL. Đăng xuất/khởi động lại đặt lại các bản nháp này. Admin vẫn đọc lộ trình SQL; bản nháp frontend mới chưa xuất hiện bên admin.
- Điểm:10%chuyên cần+30%giữa kỳ+60%cuối kỳ. GPA hệ4 có A/B+/B/C+/C/D+/D/F, không A+. Xem [học vụ và CSDL](docs/DATABASE.md).

## Nơi tiếp tục làm việc

- [Kiến trúc và trách nhiệm file](docs/ARCHITECTURE.md)
- [Bản đồ37 màn XML](docs/XML_SCREEN_MAP.md)
- [API cho nhóm backend](docs/API.md)
- [CSDL, seed và giới hạn học vụ](docs/DATABASE.md)
- [Phần frontend cần nối backend](docs/FRONTEND_HANDOFF.md)
- [Cách chạy kiểm tra](docs/TESTING.md)
- [Danh sách tự kiểm tra chức năng](docs/ACCEPTANCE_CHECKLIST.md)
- [Kế hoạch](plan.md), [tiến độ](todo.md)

Không chia sẻ `.venv`, `.deps`, `build`, `.gradle`, `.idea`, `local.properties`, `backend/data`, file SQLbackup, token hoặc mật khẩu thực. Dữ liệu khởi tạo có thể chia sẻ nằm trong `backend/seed`; schema nằm `backend/schema.sql`. SQLite cũ không còn sử dụng và đã gỡ.
