# Kiểm tra

Đã gỡ hai test ví dụ mặc định của Android Studio. Giữ test học vụ, quyền, dữ liệu, UI và hồi quy vì chúng bảo vệ chức năng khi nhóm thay backend. Không chạy các bài ghi dữ liệu vào CSDL chính.

## Build và kiểm tra đơn vị

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest
.\backend\.venv\Scripts\python.exe -m unittest discover -s backend -p "test_*.py" -v
.\backend\.venv\Scripts\python.exe .\tools\audit_xml_ui.py
```

Cần chạy script khởi tạo ít nhất một lần để có `.venv`. Testbackend dùng SQL Server thực nhưng tạo database `HNUE_Test_*`/`HNUE_SetupTest_*` riêng rồi xóa đúng database thử. Academic/Curriculum là kiểm tra logic; Bootstrap kiểm tra cài mới và chạy lặp; System kiểm traAPI/phân quyền/ghi đọc/thông báo/thu hồi phiên.

Javaunit hiện9 bài: chuẩn hóa tìm kiếm/sắp học kỳ, nhãn bộ chọn, lộ trình trong phiên, lịch sử tìm kiếm. Audit kiểm tra37XML, widget inflate từ XML và endpoint bảo vệ không bị xóa. Số bài có thể thay đổi khi bổ sung nghiệp vụ, không bỏ assertion để khớp số lượng.

## Android trên máy ảo

Mở emulator; build/install debugAPK và AndroidTestAPK. Dùng API thử riêng:

```powershell
.\backend\.venv\Scripts\python.exe .\tools\start_test_fixture.py
adb -s emulator-5554 reverse tcp:8765 tcp:18765
```

Giữ terminal fixture mở. Nó tự tạo dữ liệu từ seed trongrepo, không đọc bảng điểm/database chính. Thêm tài khoản marker firstlogin để test từ chối chạy ghi trên API chính.

Chạy từng nhóm bằng adb (thay serial nếu cần):

```powershell
adb -s emulator-5554 shell am instrument -w -e xmlFixture true -e class com.example.duancongnghe.XmlScreensRegressionTest#allXmlScreensAndExistingFlows com.example.duancongnghe.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5554 shell am instrument -w -e class com.example.duancongnghe.RoadmapFrontendTest,com.example.duancongnghe.SearchHistoryUiTest,com.example.duancongnghe.ChoiceInteractionTest com.example.duancongnghe.test/androidx.test.runner.AndroidJUnitRunner
```

Bài hồi quy32màn/entry máy chủ + hai nhómfrontend bao phủ37 màn hiện hành. Không hiểu danh sách phương án ví dụ ởUI là dữ liệu đã ghiSQL. Các bàiUI chụp ảnh tại thư mục app external files trên emulator.

Fixture là dữ liệu có trạng thái: sau bài có tạo tài khoản/resetmật khẩu/đọc thông báo, khởi động fixture mới khi cần kết quả ban đầu. Ctrl+C tự dọn database. Nếu bị đóng cưỡng bức, dùng `tools/cleanup_test_fixture.py` sau khi dừng đúng tiến trình fixture; helper chỉ chấp nhận tên database thử đúng mẫu từ metadata.

Tắt animation trên emulator khi chạyEspresso nếu gặp ngắt main-thread interrogation, rồi khôi phục thiết lập cũ sau kiểm tra. Không coi crash của runner là app đã đạt hồi quy; phải chạy lại và đọc kết quả.

Các bài đặc biệt: LoginFeedbackTest#unavailableServerDoesNotMarkPasswordWrong cần `-e offlineLogin true` và reverse tới cổng không chạy. NotificationFlowTest có thử lỗi/độtrễ đọc, XmlScreensRegressionTest#networkErrorAndRetry có lỗi503; tạo các fileflag `xml-fail-read.flag`, `xml-delay-read.flag`, `xml-fail-courses.flag` trong `tools/.runtime` theo kịch bản và bỏ flag đúng lúc Thử lại. Các bài này không chạy mặc định vớiAPI chính. Không báo bàibịAssume bỏ qua là đã kiểm tra thành công.

Sau kiểm tra: dừng fixture, trả thiết bị về API chính:

```powershell
adb -s emulator-5554 reverse tcp:8765 tcp:8765
```

Tài khoảnseed chỉ dành cho chạy cục bộ. Không đưa database/phiên/hash mật khẩu thật, ảnhlog chứa dữ liệu riêng lênGit.
