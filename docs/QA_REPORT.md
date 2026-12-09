# Kết quả kiểm tra bản bàn giao — 09/12/2026

## Mã nguồn và hành vi

- Giữ 37 màn XML và các endpoint hiện có. Đã dọn mã/tài nguyên không còn đường gọi, hai test mẫu, SQLite và cache cũ; giữ các kiểm tra nghiệp vụ/API/UI.
- Định dạng Java/Python/XML. So sánh AST Python xác nhận việc định dạng và tách sáu hàm học vụ không đổi nội dung hàm.
- Danh mục 75 môn giảm từ 77 lượt đọc SQL xuống 3 ở đường sinh viên (admin từ 76 xuống 2). So sánh toàn bộ JSON cho admin/sv01/sv50 trước/sau: giống nhau.

## Kiểm tra tự động

| Kiểm tra | Kết quả |
|---|---|
| Backend ở bản nguồn chính sau tối ưu | 13/13 bài qua |
| Backend ở bản sao sạch, không có .deps | 13/13 bài qua |
| Unit Java | 9/9 bài qua |
| Audit tài nguyên và API | 37 XML, parse tài nguyên, không dựng widget bằng Java, không mất endpoint |
| Hồi quy Android dữ liệu/quyền/luồng chính | Qua 32 màn/entry, 45.623 giây |
| Lộ trình frontend, lịch sử tìm kiếm, bộ chọn | 6/6 bài qua trên APK của bản sạch, 47.409 giây |

Hai nhóm Android bao phủ tổng 37 màn hiện hành (có màn trùng giữa các nhóm). Không hiểu số màn là mọi tổ hợp thao tác trên mọi thiết bị đều đã được nghiệm thu; người dùng còn checklist để kiểm tra thủ công.

## Mô phỏng thành viên nhóm tải nguồn

Tạo một thư mục chỉ có file bàn giao, không có build/.idea/.gradle/local.properties/.deps/.venv/dữ liệu riêng. Dùng script root để tạo .venv mới, cài requirement, tạo CSDL mới, rồi dùng Gradle Wrapper build APK/test APK và unit test: thành công, 67 task chạy từ đầu trong33 giây. SDK/JDK và Internet/dependency cache của máy kiểm tra vẫn là hạ tầng bên ngoài, không nằm trong ZIP.

API của bản sạch đăng nhập được admin/sv01/sv50, có75 môn và mỗi sinh viên50 tín chỉ. Chạy setup lần nữa trả new_students=[] và curriculum_imported=false, không nhân đôi dữ liệu; test bootstrap cũng xác nhận mật khẩu đã đổi không bị đặt lại. Chính APK của bản này đã được cài và kiểm tra trên emulator.

Đây là kiểm tra từ nguồn sạch trên cùng máy Windows, không khẳng định đã trực tiếp thử trên máy tính vật lý khác. Máy nhận cần các điều kiện trong README (Android Studio/SDK/JDK/Python/SQL Server/ODBC). Chưa nghiệm thu triển khai Internet, HTTPS, thiết bị Android vật lý hoặc mọi kích thước màn hình.

## Dữ liệu chính và trạng thái cuối

Đã sao lưu nguồn/SQL riêng ngoài gói chia sẻ. So sánh 14 bảng nghiệp vụ còn lại: không đổi. Chỉ xóa hai môn inactive DEMO201/DEMO101 không còn liên kết và thêm một dòng nhật ký dọn. CSDL chính còn3 tài khoản,36 bản ghi điểm,2 lộ trìnhSQL,75 học phần; giữ hồ sơ/điểm/lịch sử.

Đã dừng API thử, dọn các CSDL thử tạo trong đợt này, trả cổng ADB/animation và chạy API chính bằng .venv chuẩn. App đăng nhập sv01, hiển thị Trần Quốc Huy và50/125 tín chỉ trên HNUE_Learning.

Lộ trình/đề xuất AI sinh viên vẫn là frontend trong phiên; nhóm backend cần nối tiếp đúng tài liệu. Chưa tạo hoặc đẩy repo GitHub theo yêu cầu mới nhất của người dùng.
