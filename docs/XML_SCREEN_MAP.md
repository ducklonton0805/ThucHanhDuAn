# Bản đồ 37 màn XML

Tất cả XML ở `app/src/main/res/layout/`. Java chỉ inflate/bind/sự kiện. `activity_main.xml` là khung toolbar/nội dung/navigation, không phải ảnh ghép mọi trang. `activity_launch.xml` là màn mở đầu.

| Màn | File XML | Java / chức năng |
|---|---|
| Chi tiết tài khoản | [screen_account_detail.xml](../app/src/main/res/layout/screen_account_detail.xml) | `ServerScreens.account` — Khóa/mở,cấp lại mật khẩu,phân quyềnstudent |
| Quản lý điểm | [screen_admin_grades.xml](../app/src/main/res/layout/screen_admin_grades.xml) | `ServerScreens.adminGrades` — Danh sách sinh viên/môn/kỳ,mở nhập/sửa |
| Trang chủ admin | [screen_admin_home.xml](../app/src/main/res/layout/screen_admin_home.xml) | `ServerScreens.adminHome` — Đếm sinh viên/học phần,6lối vào quản trị |
| Trợ lý AI | [screen_advice.xml](../app/src/main/res/layout/screen_advice.xml) | `ServerScreens.advice` — Giữ giao diện đang phát triển,không gọiAI |
| Nhật ký quản trị | [screen_audit.xml](../app/src/main/res/layout/screen_audit.xml) | `ServerScreens.audit` — 100thao tác,gắn actor/đối tượng/ngày |
| Cách tính điểm | [screen_calculation.xml](../app/src/main/res/layout/screen_calculation.xml) | `ServerScreens.results` — Công thức10/30/60,thang8mức,GPA,tín chỉ,học lại |
| Tra cứu/quản lý học phần | [screen_catalog.xml](../app/src/main/res/layout/screen_catalog.xml) | `ServerScreens.catalog` — 4nhóm,trạng thái,tìm không dấu,đếm kết quả;adminthêm môn |
| Chi tiết học phần | [screen_course_detail.xml](../app/src/main/res/layout/screen_course_detail.xml) | `ServerScreens.course` — Mã/tên/tín chỉ,điểm chữ,nhãn đạt,thêm vào kế hoạch/chỉnh sửa |
| Thêm/sửa học phần | [screen_course_edit.xml](../app/src/main/res/layout/screen_course_edit.xml) | `ServerScreens.editCourse` — Mã,tên,tín chỉ,nhóm,tiên quyết,giới thiệu,lưuAPI |
| Chương trình đào tạo | [screen_curriculum.xml](../app/src/main/res/layout/screen_curriculum.xml) | `ServerScreens.curriculum` — Ngành,thời gian,tín chỉ,khối kiến thức,danh sách mã duy nhất |
| Điểm thành phần | [screen_grade_detail.xml](../app/src/main/res/layout/screen_grade_detail.xml) | `ServerScreens.gradeDetail` — Tổng,chữ/hệ4,ba thành phần,nhãn đạt,xử lý thiếu điểm |
| Nhập/sửa điểm | [screen_grade_edit.xml](../app/src/main/res/layout/screen_grade_edit.xml) | `ServerScreens.gradeForm` — Chọn sinh viên/môn,kỳ,ba điểm,xem trước,lưuSQL |
| Đăng nhập | [screen_login.xml](../app/src/main/res/layout/screen_login.xml) | `StudentScreens.login` — Đăng nhập mã sinh viên/admin, mật khẩu, quên mật khẩu |
| Đăng thông báo | [screen_notification_create.xml](../app/src/main/res/layout/screen_notification_create.xml) | `ServerScreens.createNotification` — Tiêu đề,nội dung,lưu thông báo |
| Nội dung thông báo | [screen_notification_detail.xml](../app/src/main/res/layout/screen_notification_detail.xml) | `ServerScreens.notificationDetail` — Nội dung, tự lưu đã đọc, Thử lại khi lưu lỗi; bỏ nút đánh dấu thủ công |
| Thông báo | [screen_notifications.xml](../app/src/main/res/layout/screen_notifications.xml) | `ServerScreens.notifications` — Danh sách nền/chấm xanh cho chưa đọc; mở nội dung tự lưu đọc; admin đăng thông báo |
| Đổi mật khẩu | [screen_password.xml](../app/src/main/res/layout/screen_password.xml) | `ServerScreens.password` — Mật khẩu hiện tại,mới,khớp xác nhận,bắt buộc lần đầu |
| Chi tiết lộ trình | [screen_plan_detail.xml](../app/src/main/res/layout/screen_plan_detail.xml) | `ServerScreens.planDetail` — Admin xem học phần, cảnh báo và đánh dấu đã xem xét/cần điều chỉnh |
| Lịch sử lộ trình | [screen_plan_history.xml](../app/src/main/res/layout/screen_plan_history.xml) | `ServerScreens.planHistory` — Phiên bản,ngày,trạng thái,các môn trong snapshot |
| Danh sách lộ trình | [screen_plans.xml](../app/src/main/res/layout/screen_plans.xml) | `ServerScreens.plans` — Admin xem danh sách lộ trình trong SQL; sinh viên dùng frontend mới |
| Hồ sơ hai vai trò | [screen_profile.xml](../app/src/main/res/layout/screen_profile.xml) | `ServerScreens.profile` — Tên,tài khoản,ngành/khóa cho sinh viên,đổi mật khẩu/đăng xuất |
| Khôi phục mật khẩu | [screen_recover.xml](../app/src/main/res/layout/screen_recover.xml) | `StudentScreens.recover` — Hướng dẫn tài khoản trường cấp, trở lại đăng nhập |
| Gửi yêu cầu | [screen_request_create.xml](../app/src/main/res/layout/screen_request_create.xml) | `ServerScreens.createRequest` — Tiêu đề,nội dung,gửiSQL |
| Trao đổi/đánh giá | [screen_request_detail.xml](../app/src/main/res/layout/screen_request_detail.xml) | `ServerScreens.requestDetail` — Nội dung,phản hồi;admintrả lời;sinh viênchọn sao/lưu |
| Bảng điểm | [screen_results.xml](../app/src/main/res/layout/screen_results.xml) | `ServerScreens.results` — Tín chỉ/GPA4/TB10,lọc kỳ đúng thứ tự,dòng điểm,chữ/hệ4 |
| Thêm môn từ danh mục | [screen_roadmap_add.xml](../app/src/main/res/layout/screen_roadmap_add.xml) | `RoadmapFrontend.addCatalogCourse` — Chọn bản nháp/kỳ, chống trùng mã môn |
| Chỉnh sửa môn trong lộ trình | [screen_roadmap_course.xml](../app/src/main/res/layout/screen_roadmap_course.xml) | `RoadmapFrontend.course` — Đổi kỳ hoặc xóa học phần khỏi bản nháp |
| Chi tiết lộ trình | [screen_roadmap_detail.xml](../app/src/main/res/layout/screen_roadmap_detail.xml) | `RoadmapFrontend.detail` — Nhóm môn theo kỳ, tổng tín chỉ, sửa/xóa |
| Tạo/sửa lộ trình | [screen_roadmap_edit.xml](../app/src/main/res/layout/screen_roadmap_edit.xml) | `RoadmapFrontend.edit` — Tên, mục tiêu, nhịp học và kiểm tra nhập liệu |
| Lộ trình học tập | [screen_roadmap_overview.xml](../app/src/main/res/layout/screen_roadmap_overview.xml) | `RoadmapFrontend.overview` — Danh sách bản nháp, tạo/sửa/xóa trong phiên |
| Mục tiêu học tập | [screen_roadmap_preferences.xml](../app/src/main/res/layout/screen_roadmap_preferences.xml) | `RoadmapFrontend.preferences` — Khung nhập mục tiêu, định hướng, nhịp học, kỳ bắt đầu |
| Phương án gợi ý | [screen_roadmap_suggestions.xml](../app/src/main/res/layout/screen_roadmap_suggestions.xml) | `RoadmapFrontend.suggestions` — Ba phương án ví dụ, chọn và lưu vào bộ nhớ phiên |
| Cấu hình học vụ | [screen_settings.xml](../app/src/main/res/layout/screen_settings.xml) | `ServerScreens.settings` — Tổng tín chỉ/giới hạn kỳ,lưuAPI |
| Trang chủ sinh viên | [screen_student_home.xml](../app/src/main/res/layout/screen_student_home.xml) | `ServerScreens.home` — Tên/ngành/khóa, tín chỉ/GPA,5lối vào chức năng |
| Yêu cầu hỗ trợ | [screen_support.xml](../app/src/main/res/layout/screen_support.xml) | `ServerScreens.support` — Sinh viêngửi,xem/đọc;adminquản lý yêu cầu |
| Cấp tài khoản | [screen_user_create.xml](../app/src/main/res/layout/screen_user_create.xml) | `ServerScreens.createUser` — Username,tên,vai trò,ngành,khóa,mật khẩu tạm |
| Danh sách tài khoản | [screen_users.xml](../app/src/main/res/layout/screen_users.xml) | `ServerScreens.users` — Danh sách, cấp mới và mở chi tiết |

Menu học phần: ServerScreens.catalog. Lịch sử tìm: CatalogSearchHistory + SearchHistoryStore. Bộ chọn: ChoiceField/ChoiceSpinner. Thành phần chung: Ui.java và item_*/view_*/section_* trong res/layout.

Preview: theme dùng sans-serif; dùng Design + Zoom to Fit nếu đang chỉ thấy nền/phóng quá lớn. Preview không chạy API nên danh sách runtime có thể rỗng. tools:text/tools:visibility chỉ là dữ liệu thiết kế; chạy app mới kiểm tra đăng nhập, dữ liệu SQL và tương tác đầy đủ.
