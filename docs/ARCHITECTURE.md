# Kiến trúc bàn giao

```text
Android Java/XML → ApiClient (HTTP loopback qua adb reverse) → Python API → SQL Server
        ├─ RoadmapFrontend → RoadmapDrafts (bộ nhớ phiên)
        └─ CatalogSearchHistory → SearchHistoryStore (SharedPreferences trên thiết bị)
```

## Android

Nguồn Java: `app/src/main/java/com/example/duancongnghe/`.

| File | Trách nhiệm |
|---|---|
| LaunchActivity | Logo/màn mở đầu, chuyển sang MainActivity |
| MainActivity | Khung toolbar, bottom navigation, lịch sử điều hướng, Back/logout, system/keyboard insets |
| StudentScreens | Bind màn đăng nhập và hướng dẫn khôi phục tài khoản |
| ServerScreens | Bind các màn dùngAPI, phân nhánh admin/sinh viên; không dựng widget bằng Java |
| ApiClient | HTTP ngoài main thread, token trong bộ nhớ, chuyển kết quả về UI; bỏ callback khác phiên/Activity đóng |
| Ui | Inflate các layout dùng chung, bind dữ liệu, xác nhận/OK trong Activity |
| ChoiceField / ChoiceSpinner / ChoiceLabels | Bộ chọn XML và bảng trượt dùng chung, tìm không dấu, giữ giá trị dữ liệu |
| AcademicText | Tìm kiếm không dấu/đ/khoảng trắng, sắp học kỳ theo năm rồi kỳ |
| RoadmapFrontend / RoadmapDrafts | Bảy màn lộ trình và trạng thái bản nháp trong phiên |
| CatalogSearchHistory / SearchHistoryStore / SearchHistory | Khung chip, Sửa/Xong, lưu tối đa 8từ khóa theo server+tài khoản |

XML nằm `res/layout`. `screen_*` là37 màn, `item_*` là dòng/thẻ, `view_*`/`section_*` là thành phần, `sheet_*` là bảng trượt. Màu ở `res/values/colors.xml`, styles ở `xml_ui_styles.xml`. Giữ widget/geometry trong XML khi thêm màn mới. Insets động ở MainActivity là ngoại lệ cần cho bàn phím/system bars.

## Backend và dữ liệu

`academic.py` tách riêng các quy tắc điểm/GPA, trạng thái học và nhóm học phần, không phụ thuộcSQL. `server.py` quản lý các API hiện có; `database_sqlserver.py` là ranh giới lưu trữ. Các thao tác HTTP dùng transaction và tham sốSQL, kiểm tra user/role/quyền sở hữu. Mật khẩu scrypt+salt, token lưuSHA256 trongSQL. Điểm tổng và GPA tính phía server; không tin điểm tổng client gửi.

`bootstrap.py` là đường cài mới có kiểm tra chạy lặp. `seed/curriculum.json` giữ đầu vào chương trình; `seed/students.json` chỉ giữ thông tin cần khởi tạo, không chứa idSQL, phiên, password_hash hoặc đường dẫn máy cũ.

Không có Firebase/SQLite đang chạy, không cần MySQL. `.deps` là cache cũ tại máy người phát triển và bị bỏ khỏi repo; môi trường mới dùng `.venv`.

## Nguyên tắc nối tiếp

Giữ endpoint/JSON hiện tại hoặc thêm adapter tương thích trước khi đổi server. Không đặtSQLtrực tiếp vào Activity. Chỉ xóa bảng/cột khi đã rà mọi consumer và có migration/sao lưu; các bảng hiện còn dùng cho nghiệp vụ/API hoặc dữ liệu chương trình. Những thiếu sót cần phát triển nằm trong FRONTEND_HANDOFF và DATABASE, không bị che bởi dữ liệu mẫu.

Danh mục được đọc theo lô: với 75 môn, đường sinh viên dùng 3 lần đọc SQL thay vì 77; JSON đầu ra cho admin và hai sinh viên đã đối chiếu bằng nhau trước/sau tối ưu.
