# Phần cần nối backend

## Lộ trình sinh viên

Giao diện đã có7màn XML `screen_roadmap_*`: tổng quan, mục tiêu, phương án, chi tiết, tạo/sửa, sửa môn và thêm môn từ danh mục. Java ở RoadmapFrontend, mô hình ở RoadmapDrafts.

Hiện có đủ thao tác UI: tạo/sửa/xóa phương án, xác nhận xóa, thêm môn, đổi kỳ/xóa môn, tổng tín chỉ, rỗng/thiếu dữ liệu, chặn trùng mã. Trạng thái chỉ tồn tại trong bộ nhớ phiên, đặt lại khi đăng xuất/khởi động lại. Định hướng/mục tiêu là khung nhập để AI dùng sau; ba phương án được chia từ cùng6môn ví dụ, chưa suy luận từ hồ sơ. Mục Trợ lý AI là giao diện chờ phát triển.

Mô hình hiện tại:

```text
Plan { id, name, goal, pace, courses[] }
Course { code, name, credits, term }
AI inputs { goal, direction, pace, startTerm }
```

Khi nốiSQL: thay RoadmapDrafts bằng repository/adapter, tải/lưu phương án theo tài khoản và ánh xạ id/version/status thật vào XML. Bổ sung API sửa tên/mục tiêu, xóa kế hoạch, chọn/gửi phương án và trạng thái loading/error/retry. Chưa có API sửa/xóa kế hoạch hiện hành; không giả định POST/plans làm đủ CRUD. Giữ cảnh báo điều kiện học vụ từ server; client không tự quyết định đủ tiên quyết.

API lộ trình SQL cũ vẫn dùng cho admin xem xét/lịch sử; sinh viên không có lối vào giao diệnSQL cũ. Do đó bản nháp frontend hiện chưa xuất hiện ở admin. Cần hợp nhất hai luồng dữ liệu ở đợt backend, không thêm lại nút vào hệ thống cũ.

## Lịch sử tìm kiếm

Có khung chip xanh nhạt dưới ô tìm. Nhấn Tìm trên bàn phím hoặc mở kết quả mới lưu; không ghi từng ký tự. Bấm chip tìm lại. Sửa → Xong + dấu×, bấm thân chip/× đểxóa. Giới hạn8từ/80 ký tự, gộp không dấu/hoa-thường/khoảng trắng. Tách theo tài khoản và server trong SharedPreferences app-private; đăng nhập lại vẫn còn, chưa đồng bộ giữa các thiết bị/SQL.

## Những phần dùng SQL hiện tại

Tài khoản/phân quyền/đổi mật khẩu, danh mục/chương trình, bảng điểm/GPA, hỗ trợ/phản hồi/đánh giá, thông báo/badge/trạng thái đọc, cấu hình và nhật ký admin. Xem API.md để nối tiếp mà không đổi hành vi.

## Lưu ý trước khi nghiệm thu học vụ

Tiên quyết nhiều môn đang được xem làAND, còn nhóm cần xác minh và chưa cóAND/OR/đồng tiên quyết hoàn chỉnh. Admin sửa tiên quyết đơn chưa đồng bộ hết bảng quan hệ nhiều môn. Lịch mở lớp, đăng ký học phần thật và kiểm tra trùng lịch chưa có. ThangGPA/phương pháp lấy điểm cao nhất hiện theo yêu cầu dự án, chưa được xác nhận là quy chế chính thức áp dụng cho mọi khóa. Hồ sơ/điểmseed là dữ liệu tự tạo; không dùng tên giống thật để khẳng định hồ sơ đã được trường xác thực.
