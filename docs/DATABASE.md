# CSDL và dữ liệu

SQL Server, Windows Authentication, ODBC 18. `backend/schema.sql` là định nghĩa tạo mới và migration bổ sung cột. Backend không dùng SQLite. Không đưa filedatabase/backup thật lên Git; mã nguồn dùng `backend/seed` để khởi tạo trên máy khác.

## Các bảng

| Bảng | Dữ liệu / quan hệ |
|---|---|
| users | Tài khoản/sinh viên, role, active,must_change,major,cohort; scrypt password_hash. Email/phone là khóa cũ của API, app không hiện |
| sessions | SHA256token,user_id,expires; không nằm trong seed |
| courses | Mã môn duy nhất, tên,tín chỉ,nhóm,prerequisite đơn; thông tin chương trình,review_required,counts_toward_degree |
| grades | student_id→users,course_code→courses,term; attendance/midterm/final vàscore; UNIQUE(student_id,course_code,term) |
| plans | Kế hoạch SQL,student_id,name,goal,status,version,updated |
| plan_items | Môn/kỳ của kế hoạch; khóa(plan_id,course_code) |
| plan_versions | SnapshotJSON của các phiên bản trước |
| requests | Yêu cầu hỗ trợ, phản hồi,trạng thái,đánh giá1–5 |
| notifications | Nội dung thông báo nhà trường |
| notification_reads | Khóa(user_id,notification_id) để phân biệt đã đọc từng người |
| settings | required_credits/credit_limit, mặc định125/20 |
| audit | actor_id,action,object_id,created |
| curricula | Phiên bản chương trình,URL/hash/ngày/khối tín chỉ/tổngquan |
| curriculum_entries | Mỗi dòng/biến thể nguồn gắn với mã môn, giữ dữ liệu đối chiếu |
| course_prerequisites | Nhiều môn tiên quyết theo chương trình/môn, có cờ cần xác minh |
| curriculum_issues | Vấn đề dữ liệu chương trình cần nhóm xác nhận |
| conversations | API tư vấn quy tắc cũ; giao diện AI chưa gọi |

Các bảng này còn được API/importer sử dụng. Đợt dọn gỡSQLite/bản sao cục bộ và dữ liệu thử không cần chia sẻ, không tùy tiện xóa bảng nghiệp vụ hoặc làm mất lịch sử SQL hiện có.

## Dữ liệu khởi tạo

- `seed/curriculum.json`: snapshot cấu trúc CTĐT CNTT FIT HNUE công bố29/07/2023,125tín chỉ. Nguồn https://fit.hnue.edu.vn/chuong-trinh-dao-tao/cu-nhan-cong-nghe-thong-tin.html .
- Import75 mã duy nhất,46 liên kết tiên quyết. COMP106=Nhập môn Khoa học máy tính; COMP107=Tiếng Việt thực hành. COMP107 là mã ứng dụng được đặt theo yêu cầu vì nguồn trùngCOMP106, không khẳng định đó là mã chính thức của trường.
- Nhóm AI trên app đang ánh xạ định hướng Khoa học dữ liệu theo yêu cầu giao diện. Thể chất/Quốc phòng không tính vào125tín chỉ bằng cấp.
- `seed/students.json`: Trần Quốc Huy/sv01 và Nguyễn Minh Anh/sv50, khóaK73;18 môn/50 tín chỉ mỗi người. Hồ sơ/điểm tự tạo, không lấy từ hệ thống sinh viên trường. Không chứa idSQL/phiên/password_hash/đường dẫn máy.
- `bootstrap.py --development` băm mật khẩu lúc tạo tài khoản. Chỉ tạo sinh viên/điểm/kế hoạch nếu username chưa tồn tại; không ghi đè dữ liệu người dùng đã sửa. Nếu muốn dữ liệu hoàn toàn mới để thử, dùng một tên database mới thay vì xóa database chính.

## Điểm và học lại

Điểm tổng=10%chuyên cần+30%giữa kỳ+60%cuối kỳ, làm tròn2chữ số. A>=8.5→4; B+>=8→3.5; B>=7→3; C+>=6.5→2.5; C>=5.5→2; D+>=5→1.5; D>=4→1; F<4→0. Không cóA+. GPA là trung bình có trọng sốtín chỉ, chọn điểm cao nhất mỗi mã, loại môn counts_toward_degree=0; không lấyTB10chia2.5.

Xem thông tin và các môn đã học:

```sql
USE HNUE_Learning;
SELECT id,username,name,major,cohort,active FROM dbo.users WHERE username=N'sv01';
SELECT c.code,c.name,c.credits,g.term,g.attendance_score,g.midterm_score,g.final_score,g.score,
       COUNT(*) OVER(PARTITION BY g.student_id,g.course_code)-1 AS so_lan_hoc_lai
FROM dbo.grades g
JOIN dbo.users u ON u.id=g.student_id
JOIN dbo.courses c ON c.code=g.course_code
WHERE u.username=N'sv01'
ORDER BY c.code,g.term;
```

Số lần học lại theo dữ liệu hiện tại= số dònggrades của môn−1. Schema chưa phân biệt nhiều lần thi lại trong cùng một học kỳ (khóa UNIQUEnói trên). Thứ tự học kỳ ởUI dùng AcademicText, không sắp chuỗiSQL đơn thuần. Chưa xác nhận thangGPA/chính sách điểm cao nhất theo mọi khóa của trường.

## Giới hạn tiên quyết cần backend hoàn thiện

Quan hệ nhiều môn hiện được xử lý dạngAND; nhóm có cờreview_required cần xác minh. Chưa đủ mô hìnhAND/OR/đồng tiên quyết. Admin sửa prerequisite đơn chưa đồng bộ đầy đủ vào course_prerequisites. Chưa có đăng ký lớp thực tế/lịch mở lớp/kiểm tra trùng thời khóa biểu. Không coi bản nháp frontend hoặc cảnh báo dự kiến là xác nhận đủ điều kiện đăng ký.
