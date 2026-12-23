# CookBookAI — kiểm thử quản trị ngày 23/12/2026

Thiết bị chạy thử là Pixel 8 API 34, màn hình 1080 × 2400. Phiên Firebase sử dụng ở hai giao diện R2 có cùng UID và vai trò Admin. Đã kiểm tra riêng một phiên chưa đăng nhập. Không tạo tài khoản. Không chỉnh App Check, Play Integrity, keystore hay Rules đang dùng.

| Luồng | Kết quả | Phạm vi |
| --- | --- | --- |
| Thêm và sửa món | Đạt | Đọc lại từ máy chủ, cùng ID, thời gian 6 → 9 phút và khẩu phần 2 → 4 |
| Ẩn và khôi phục | Đạt | Đã kiểm tra bộ lọc và tìm kiếm, khôi phục giữ nguyên nội dung. Khi kiểm kê sau đó, cả ba món QA đều đã ẩn |
| Xem đầy đủ món ẩn | Đạt | Đã mở thẻ Admin, kiểm tra trạng thái, khẩu phần, bước nấu, đánh giá và điều kiện chặn xóa |
| Xóa vĩnh viễn | Chưa đạt trên Firebase thật | Đã thêm xác nhận và xử lý phía máy chủ, chưa triển khai. Món mẫu được giữ vì xóa bản ghi ghi đè sẽ làm món mẫu xuất hiện lại |
| Thể loại | Đạt một phần | Đã tạo thể loại QA ở đợt đầu, kiểm tra mở chi tiết, liệt kê món ẩn, chọn món và nhóm đích rồi hủy ở bước xác nhận. Đọc lại món vẫn ở nhóm cũ. Chưa ghi thử đổi tên, chuyển nhóm và xóa nhóm rỗng. Sáu nhóm mặc định vẫn được bảo vệ |
| Đề xuất và duyệt | Đạt trên hai giao diện | Xác nhận trạng thái Cho duyet → Da duyet và công thức đã tạo. Món đã ẩn không hiện ở trang chủ. Chưa thử từ chối |
| Gửi và xử lý phản hồi | Đạt trên hai giao diện | Firestore và giao diện xác nhận Moi → Da xu ly. Chưa thử ẩn rồi khôi phục phản hồi |
| Đánh giá | Đạt | Đổi 5 → 4 ở phía người dùng. Thay đổi thử 4 → 2 → 4 được cập nhật trên màn hình Admin. Một món có sẵn với hai đánh giá tổng 9 hiển thị 4,5 ở cả hai màn hình, chỉ đọc |
| Phân quyền | Đạt một phần | Admin được ghi dữ liệu QA. Khách đọc được món, bị chặn sửa món và truy vấn đề xuất, phản hồi. Chưa xác minh tài khoản thường đã đăng nhập với UID khác hoặc cách ly dữ liệu giữa hai tài khoản |
| Tổng quan, tài khoản | Đạt một phần | Kiểm tra thống kê, tải lại, mở tài khoản, hủy đăng xuất. Chưa đổi mật khẩu, chưa thử đầy đủ các đường điều hướng và phân tích ưu tiên đề xuất bằng AI |
| Gemini | Đạt với trợ lý nấu ăn | Đã nhận câu trả lời thật từ Gemini. Chưa kiểm thử mọi mô hình dự phòng |
| Đọc tiếng Việt | Đạt ở mức dịch vụ | Đã nhận sự kiện bắt đầu và hoàn tất đọc câu thử. Chưa đánh giá bằng tai hoặc kiểm tra micro thật |
| Edge-to-edge | Đạt trên thiết bị thử | Tiêu đề ở y=172, giới hạn trên 132 px, khoảng dưới 63 px bằng thanh điều hướng. Có kiểm tra insets mô phỏng. Chưa thử thiết bị vật lý và các phiên bản Android khác |
| Debug và Release | Đạt build và kiểm thử đơn vị | Mỗi cấu hình 8/8. Debug chạy trên máy ảo. Release chưa ký, chưa cài trên thiết bị. Bộ mô phỏng xử lý xóa phía máy chủ đạt 8/8 |

## Kiểm kê Firestore

Đã đối chiếu tên, ID và trạng thái, khóa liên kết của nhóm, nội dung hai đánh giá cùng thời điểm tạo món trước khi gửi giao dịch xóa. Máy chủ trả PERMISSION_DENIED. Sau giao dịch đọc lại đủ 10 tài liệu. Không xóa riêng từng phần. Không lưu UID đầy đủ trong báo cáo.

| Tên QA | Đường dẫn hoặc quan hệ | Trạng thái |
| --- | --- | --- |
| QA-CookBook-R2 | mon_an/cloud_qIUZ13puUUs7cjaysecL | Ẩn, không có đánh giá |
| QA-CookBook-R2-Admin | mon_an/cloud_sBHFwPKcJ3kaWOc7Le8X | Ẩn |
| QA-CookBook-231226-1302 | mon_an/cloud_tlqGGJfNzVSMbbcnkvtp | Ẩn |
| QA-CookBook-R2-Admin | danh_gia_cong_thuc/cloud_sBHFwPKcJ3kaWOc7Le8X/nguoi_dung, một tài liệu | 4 sao, nội dung QA-CookBook-R2 |
| QA-CookBook-231226-1302 | danh_gia_cong_thuc/cloud_tlqGGJfNzVSMbbcnkvtp/nguoi_dung, một tài liệu | 4 sao, nội dung QA-CookBook-231226-1302 |
| QA-CookBook-231226-1302 | the_loai/h9a62q1WEMIMCYeYkSnz | Chỉ liên kết món cùng tên |
| QA-CookBook-R2 | de_xuat_mon_an/MLciHkjL1PqDpuyYdJZT | Đã duyệt |
| QA-CookBook-231226-1302 | de_xuat_mon_an/q6O1nmSdMIJm7iS0iE2Z | Đã duyệt |
| QA-CookBook-R2 | phan_hoi/VJN4gSXotObB08hCm48Y | Đã xử lý |
| QA-CookBook-231226-1302 | phan_hoi/Ss7GUZuRIW6RyKGsQrPg | Đã xử lý |

Trên thiết bị và phiên hiện tại không có yêu thích nào trong ba món thử. Lịch sử có R2-Admin và 231226-1302. Không xóa dữ liệu cục bộ. Các thiết bị khác lưu riêng trong SharedPreferences nên chưa thể xác nhận toàn bộ tham chiếu.

## Giới hạn quyền

Rules đã cung cấp không cho xóa trực tiếp mon_an, phan_hoi hoặc de_xuat_mon_an. Quyền đăng nhập Admin của ứng dụng không đồng nghĩa với quyền quản trị dự án Firebase. Không nên mở quyền xóa hàng loạt. Xem admin-backend/README.md về luồng xóa riêng món đã ẩn. Luồng này không tự dọn mười bản QA.
