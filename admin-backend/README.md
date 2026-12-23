# Quản trị CookBookAI trên Spark

Thư mục này chứa công cụ dòng lệnh chạy tại máy quản trị. Không triển khai lên Firebase. Không cần Firebase Functions hoặc thanh toán. Xem [hướng dẫn Spark](../HUONG_DAN_XOA.md).

- index.js nhận một mã yêu cầu, kiểm tra bản sao trước khi ghi. Không tự động chạy và không xử lý hàng loạt.
- delete-hidden.js thực hiện kiểm tra quyền và giao dịch. Không xử lý bốn ID món và nhóm thuộc bộ QA.
- android-demo.js chỉ chạy với Auth Emulator và Firestore Emulator trên localhost, dự án demo, máy ảo thử riêng.
- Công cụ dọn mười bản nằm trong qa-tools và không nhập mã xử lý yêu cầu của Android.
- Dùng Node 26 hoặc phiên bản phù hợp với engines. Cài bằng npm ci và giữ nguyên tệp khóa.
