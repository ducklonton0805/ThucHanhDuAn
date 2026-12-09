# API hiện hành

Base URL: `http://127.0.0.1:8765/api`. JSON UTF-8. Trừ `/health` và `/login`, cần header `Authorization: Bearer <token>`. Phản hồi lỗi `{ "error": "..." }`;401hết phiên/sai đăng nhập,403sai quyền/chưa đổi mật khẩu,404không tìm thấy,409trùng dữ liệu/xung đột phiên bản,400sai đầu vào. Đa số ghi thành công trả200. Token thô chỉ ở client, SQL lưu SHA256.

## Tài khoản

| Method/path | Quyền | Body / kết quả |
|---|---|---|
| GET /health | Không cần đăng nhập | status=ok nếu API/SQL sẵn sàng |
| POST /login | Không cần đăng nhập | username,password → token,user |
| GET /me | Đăng nhập | user hiện tại |
| POST /logout | Đăng nhập | {} → thu hồi phiên hiện tại |
| POST /password | Đăng nhập | current,new → đổi mật khẩu, thu hồi các phiên cũ |
| GET /admin/users | Admin | Danh sách tài khoản |
| POST /admin/users | Admin | username,name,password,role,major,cohort; role=student/admin; mật khẩu cấp mới>=10 ký tự |
| POST /admin/account | Admin | id + active(0/1) hoặc password; quản lý sinh viên, thu hồi phiên sau thay đổi |

Tài khoản mới/reset có must_change=1; chỉ /me,/password,/logout trước khi đổi mật khẩu. Hai tài khoảnseed và adminseed được đánh dấu đã sẵn sàng để chạy cục bộ; không phải chính sách cấp mới cho vận hành thật. Email/phone không hiện trong app; khóa cũ còn trong API/schema để không phá consumer hiện có.

## Học phần và điểm

| Method/path | Quyền | Body / kết quả |
|---|---|---|
| GET /courses | Sinh viên/admin | Danh mục active; study_group common/software/ai. Sinh viên có learning_status, best_score,best_letter_grade,best_grade_point,result_term |
| GET /curricula | Đăng nhập | Chương trình, cấu trúc/nguồn và học phần liên quan |
| POST /admin/course | Admin | code,name,credits,category,prerequisite,description; upsert theo code |
| GET /grades | Sinh viên | Các lần học của chính sinh viên, thành phần/điểm chữ/hệ4 |
| GET /academic-summary | Sinh viên | earned_credits, attempted_credits, gpa, gpa4, required_credits,remaining_credits,course_count,policy |
| GET /admin/grades | Admin | Kết quả kèm tên sinh viên/môn |
| POST /admin/grades | Admin | student_id,course_code,term,attendance_score,midterm_score,final_score; tổng10/30/60 do server tính |
| GET /settings | Đăng nhập | required_credits,credit_limit |
| POST /admin/settings | Admin | required_credits,credit_limit |
| GET /admin/dashboard | Admin | Tổng hợp tài khoản, học phần, yêu cầu chờ xử lý... |

score/thang4/điểm chữ/GPA trả từ server. Trạng thái passed khi>=4; not_taken khi chưa có điểm; failed khi điểm cao nhất<4. Mỗi mã lấy lần điểm cao nhất khi tính tích lũy, loại môn không tính bằng cấp.

## Lộ trình SQL (chưa nối frontend sinh viên mới)

| Method/path | Quyền | Body / kết quả |
|---|---|---|
| GET /plans | Sinh viên | Các kế hoạch SQL thuộc user |
| POST /plans | Sinh viên | name,goal → tạo kế hoạch |
| GET /admin/plans | Admin | Kế hoạch toàn sinh viên |
| POST /plan/item | Chủ kế hoạch | id,version,course_code,term hoặc remove=true |
| POST /plan/status | Chủ kế hoạch/admin | id,version,status; student gửi Chờ xem xét, admin Đã xem xét/Cần điều chỉnh |
| POST /plan/history | Chủ kế hoạch/admin | id → các phiên bản snapshot |

Kiểm tra version để chống lưu đè. Bản nháp cho lưu khi có cảnh báo; gửi xem xét chặn cảnh báo/thiếu môn. Môn xếp kỳ trước có thể thỏa điều kiện dự kiến của lộ trình, chưa có nghĩa đã đạt trong bảng điểm. Các endpoint chưa có sửa tên/mục tiêu/xóa kế hoạch đầy đủ. Frontend mới dùng RoadmapDrafts chứ chưa gọi chúng.

## Hỗ trợ, thông báo, nhật ký

| Method/path | Quyền | Body / kết quả |
|---|---|---|
| GET /requests | Sinh viên | Yêu cầu của mình |
| POST /requests | Sinh viên | title,message |
| GET /admin/requests | Admin | Tất cả yêu cầu |
| POST /admin/reply | Admin | id,response → cập nhật phản hồi |
| POST /request/rating | Chủ yêu cầu | id,rating từ1đến5; sau có phản hồi |
| GET /notifications | Đăng nhập | Danh sách kèm is_read theo user |
| GET /notifications/unread-count | Đăng nhập | unread_count |
| POST /admin/notification | Admin | title,body |
| POST /notification/read | Đăng nhập | id → đánh dấu của user hiện tại, trả unread_count; gọi lặp không nhân đôi |
| GET /admin/audit | Admin | Nhật ký tối đa100 dòng |
| GET/POST /advice | Sinh viên | Lịch sử/câu hỏi theo quy tắc cũ; frontend AI hiện không gọi, chưa tích hợp mô hình |

Mở thông báo tự gọi /notification/read, không có nút đánh dấu thủ công. UI giữ trạng thái chưa đọc nếu ghi lỗi và có Thử lại. Lịch sử tìm kiếm không nằm trongAPI, hiện là SharedPreferences riêng từng tài khoản trên thiết bị.

Đây là hợp đồng của phiên bản bàn giao. Cần xem thêm validation/role trong server.py khi thêm tính năng, không dựa vào việc ẩn nút trên app để thay kiểm tra quyền server.
