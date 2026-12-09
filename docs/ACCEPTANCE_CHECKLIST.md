# Tự kiểm tra chức năng trước khi bàn giao

Chạy backend, mở emulator và nối đúng cổng. Dùng CSDL thử mới nếu muốn thử cấp/khóa/reset tài khoản hoặc nhập điểm mà không ảnh hưởng dữ liệu đang dùng. Đây là danh sách để người kiểm tra tự đánh dấu, không phải tuyên bố đã nghiệm thu thủ công mọi thao tác.

## Khởi động và đăng nhập

- [ ] Logo xuất hiện rồi chuyển sang form; không có vùng trắng che nội dung.
- [ ] Sai thông tin hiện hộp thông báo giữa màn hình, phải bấm OK; nhập thiếu có hướng dẫn cụ thể.
- [ ] Icon tài khoản/khóa và mắt hiện/ẩn mật khẩu hoạt động; giữ giá trị/con trỏ, hiệu ứng chạm không tràn ô.
- [ ] sv01/sv01 và admin/admin123 đăng nhập được trên CSDL seed mới.
- [ ] Tài khoản cấp mới/reset phải đổi mật khẩu trước khi sử dụng chức năng khác.
- [ ] Back ở Trang chủ/Quản trị đăng xuất; trang con trở về đúng trang trước.

## Sinh viên

- [ ] Hồ sơ đúng tên, mã sinh viên và K73; không có email/điện thoại hoặc khóa bị lặp.
- [ ] sv01 hiển thị 50/125 tín chỉ, TB10=7.74 và GPA4=3.18 trên seed mới.
- [ ] Các nhóm tất cả/môn chung/kỹ thuật phần mềm/AI và trạng thái đạt/chưa đạt/chưa có điểm lọc đúng.
- [ ] Tìm theo mã, tên không dấu/đ; mã/tín chỉ nhỏ phía trên, tên môn đậm; nhãn đạt có viền xanh.
- [ ] COMP106 và COMP107 là hai môn riêng.
- [ ] Lịch sử chỉ lưu khi nhấn Tìm hoặc mở kết quả; chip tìm lại đúng; Sửa/Xong và × xóa đúng mục.
- [ ] Lịch sử còn khi đăng nhập lại, tài khoản khác không nhìn thấy.
- [ ] Bộ chọn học kỳ sắp đúng thứ tự; chi tiết điểm có thành phần10/30/60 và thang A/B+/B/C+/C/D+/D/F, không A+.
- [ ] Lộ trình frontend tạo/sửa/xóa được; hủy xóa giữ dữ liệu; thêm/đổi kỳ/xóa môn; không trùng mã; trạng thái rỗng rõ ràng.
- [ ] Nút Chỉnh sửa có icon bút và mở đúng màn đổi kỳ/xóa môn.
- [ ] Gợi ý AI hiển thị phương án ví dụ theo mục tiêu; không tuyên bố đã gọi AI hoặc đã lưu SQL; đăng xuất đặt lại bản nháp.
- [ ] Badge thông báo đúng số chưa đọc; mở nội dung rồi quay lại cập nhật dấu; đăng nhập lại giữ trạng thái đọc.
- [ ] Tạo yêu cầu hỗ trợ, xem phản hồi và đánh giá1–5 sao; chưa có phản hồi thì chưa đánh giá được.
- [ ] Trợ lý AI/quên mật khẩu hiển thị đúng hướng dẫn; không có tự đăng ký tài khoản.

## Admin

- [ ] Thống kê, danh sách tài khoản và chi tiết đúng dữ liệu.
- [ ] Cấp tài khoản sinh viên, khóa/mở/reset; phiên cũ bị thu hồi, điểm không mất.
- [ ] Thêm/sửa học phần, nhập điểm thành phần; bảng điểm/GPA sinh viên cập nhật sau khi tải lại.
- [ ] Xem lộ trình SQL, lịch sử phiên bản và đánh dấu đã xem xét/cần điều chỉnh.
- [ ] Bản nháp frontend mới chưa đồng bộ SQL không xuất hiện ở admin; không nhầm hai loại dữ liệu.
- [ ] Đăng thông báo làm tăng badge của sinh viên; phản hồi hỗ trợ được sinh viên xem/đánh giá.
- [ ] Thiết lập học vụ và nhật ký đúng quyền; sinh viên gọi API admin phải bị từ chối.

## Máy khác và độ bền

- [ ] Bản nguồn sạch, không có local.properties/.deps/data cũ vẫn setup/build được theo README.
- [ ] Chạy -Seed lặp không nhân đôi danh mục/điểm và không đặt lại mật khẩu đã đổi.
- [ ] Đóng/mở app vẫn đọc SQL; dừng backend báo lỗi kết nối, mở lại và nối cổng thì sử dụng được.
- [ ] Split/Design render được, dùng Zoom to Fit; phân biệt tools:text mẫu với dữ liệu API lúc chạy.
- [ ] Trả cổng/animation và dọn CSDL thử sau kiểm tra; không đưa tài khoản hay điểm của bài test vào CSDL chính.
