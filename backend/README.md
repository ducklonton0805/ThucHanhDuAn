# Backend SQL Server

Xem [README gốc](../README.md) để cài mới/chạy. Tất cả kết nối dùng ODBC 18 và Windows Authentication, mặc định `.\SQLEXPRESS/HNUE_Learning`. Không đưa thông tin SQL vào app.

## Thành phần

- `server.py`: HTTP API, phân quyền, quản lý phiên và nghiệp vụ hiện tại.
- `academic.py`: công thức điểm/GPA, trạng thái học phần và phân nhóm thuần Python, không phụ thuộc SQL/Android.
- `database_sqlserver.py`: kết nối/giao dịch, tham sốSQL và adapter MERGE cho các câu upsert đang dùng.
- `schema.sql`: schema tạo mới và migration thêm cột theo cách không mất dữ liệu.
- `bootstrap.py --development`: đọc `seed`, tạo tài khoản/danh mục/điểm/phương án cần cho phát triển. Chạy lặp không ghi đè dữ liệu đã có.
- `import_curriculum.py [FILE]`: import danh mục, mặc định `seed/curriculum.json`; có thể cập nhật dữ liệu chương trình nên chỉ chạy khi có chủ đích. Bản sao trước import/báo cáo ghi vào `data` bị gitignore.
- `start.ps1`: môi trường `.venv`, dependencies, khởi tạo và chạy API.
- `test_*.py`: kiểm tra công thức, mã học phần, API/quyền và khởi tạo từ nguồn sạch; SQL test dùng database tên ngẫu nhiên riêng rồi xóa đúng database đó.

Biến môi trường: `HNUE_SQLSERVER`, `HNUE_DATABASE`, `HNUE_ADMIN_PASSWORD` (chỉ cấp admin đầu tiên khi không dùng `-Seed`). Không tự nạp `.env`; `.env.example` chỉ giải thích cấu hình. API chỉ lắng nghe loopback. Các tài khoản chung trong chế độ development chỉ được dùng cục bộ.

[Hợp đồng API](../docs/API.md) · [CSDL](../docs/DATABASE.md) · [Kiểm tra](../docs/TESTING.md)
