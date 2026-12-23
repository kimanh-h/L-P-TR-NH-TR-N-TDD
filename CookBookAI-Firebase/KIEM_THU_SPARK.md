# Kiểm thử CookBookAI trên Spark

Kết quả dưới đây thuộc mã nguồn hiện tại và dự án demo cục bộ. Không triển khai, thay quyền, đăng ký tài khoản hoặc dọn bản ghi trên Firebase thật.

| Phạm vi | Kết quả |
| --- | --- |
| Build và unit test Debug | Đạt 8/8 |
| Build và unit test Release | Đạt 8/8. APK chưa ký, chưa chạy Release trên thiết bị |
| Kiểm tra đầu vào công cụ quản trị | Đạt 10/10 trên Node 26.15.1 |
| Firestore Emulator với Rules mới | Đạt 7/7 nhóm |
| Android Pixel 8, bản tạm chỉ đọc | Đạt kiểm tra hộp thoại xóa → yêu cầu → công cụ cục bộ → thông báo đã xóa → đọc lại món và dấu xóa |
| Thể loại | Đạt trên Firestore Emulator cho chuyển nhóm, công khai, ẩn, liên kết cũ, đổi tên, xóa, sai ID và đích đã xóa. Chưa chạy lại toàn bộ giao diện thể loại trên Android |
| Dọn QA | Đạt với đúng 10 tài liệu mô phỏng, giữ món trùng tên. Chặn khi có thêm liên kết theo tên hoặc ID, đánh giá mới, bản sao sai hoặc dữ liệu thay đổi |
| Firebase thật | Chưa đối chiếu Rules đang chạy trong lần này. Chưa thử IAM thật, App Check hoặc Play Integrity trên máy chủ |

## Những gì đã kiểm tra

- Quyền khách, người dùng thường và Admin. Không cho tự cấp quyền, xóa thẳng món hoặc thể loại, tạo yêu cầu thay Admin, sửa kết quả hoặc ghi đánh giá vào món bị ẩn, đã xóa hoặc không tồn tại. Vẫn cho đánh giá món mẫu hợp lệ. Kiểm thử quyền đối với đề xuất và phản hồi.
- Món công khai, phiên bản thay đổi, quyền bị thu hồi, yêu cầu quá hạn, đánh giá phát sinh sau preview, dữ liệu con, sửa bản sao và xử lý lặp. Kiểm tra tên nhóm và loaiId trước khi ghi. Bài thử Node gọi trực tiếp hàm giao dịch với Firestore Emulator.
- Trên Pixel 8 dùng Auth Emulator và Firestore Emulator, một tài khoản giả chỉ trong bộ nhớ Emulator. Bài thử gọi hộp thoại thật từ màn hình trung tính rồi bấm nút xác nhận. Trình thử tự duyệt duy nhất món mô phỏng. Không kiểm thử điều hướng từ đầu, quy trình nhập mã IAM thủ công hoặc máy chủ thật.
- Đối chiếu tệp AppCheckCauHinh.kt Debug và Release cùng manifest chính với bản lưu trước sửa. Không đổi cấu hình ký, SHA-256 hoặc Play Integrity. Manifest bàn giao không có chính sách mạng của APK thử.

## Node và thư viện

- Node cài trên Windows là 26.15.1, npm 11.21.3. Môi trường công cụ có thêm Node 24.24.0. Dùng đường dẫn Node 26 cho bài thử chính. Bỏ firebase-functions và yêu cầu đúng Node 22 của bộ cũ. Không đổi bản Node hệ thống. Không thử chạy Node 22.
- npm audit ban đầu báo 9 mục trung bình trong admin-backend, 8 trung bình và 5 cao trong qa-tools. Đây là số mục theo cây phụ thuộc, có thể trùng nguyên nhân. Sau khi chuyển sang firebase-admin 14.7.0 và dùng @grpc/grpc-js 1.14.7 cho SDK kiểm thử, npm ci và npm audit trên hai thư mục sạch đều báo 0 lỗ hổng tại thời điểm kiểm tra. Xem [khuyến cáo gRPC](https://github.com/advisories/GHSA-m9gg-hp2v-232j).
- npm ci vẫn báo node-domexception 1.0.0 đã lỗi thời. Đây là phụ thuộc gián tiếp của google-gax → node-fetch → fetch-blob. Không ép xóa gói gián tiếp hoặc chạy audit fix --force. Phạm vi kiểm toán npm là hai cây phụ thuộc trong gói, không bao gồm mọi công cụ toàn hệ thống.

## Chạy lại

Theo mục 1 của HUONG_DAN_XOA.md để chạy Rules. Từ mã nguồn Android, dùng Gradle với JDK của Android Studio. Lệnh dưới đây tạo APK thử riêng cho Auth Emulator HTTP chỉ tại 127.0.0.1. Không phân phối APK này. Chọn số hiệu một máy ảo dùng riêng cho kiểm thử ở lệnh ADB.

```powershell
.\gradlew.bat "-PsparkLocalDemo=true" :app:assembleDebug :app:assembleDebugAndroidTest
$env:SPARK_ADB = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $env:SPARK_ADB devices
$env:SPARK_DEVICE = Read-Host "Số hiệu máy ảo thử riêng"
& $env:SPARK_ADB -s $env:SPARK_DEVICE install -r app/build/outputs/apk/debug/app-debug.apk
& $env:SPARK_ADB -s $env:SPARK_DEVICE install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
firebase.cmd emulators:exec --project demo-cookbook-test --only auth,firestore "node admin-backend/android-demo.js"
.\gradlew.bat :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:testReleaseUnitTest
```

Trong lần chạy tại máy, Firestore Emulator 1.19.8 được khởi động trực tiếp bằng Java và Auth Emulator bằng Firebase CLI. Dùng cấu hình mặc định không có thuộc tính sparkLocalDemo để tạo hai bản APK bàn giao.
