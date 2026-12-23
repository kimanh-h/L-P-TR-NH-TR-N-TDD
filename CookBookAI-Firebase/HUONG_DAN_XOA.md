# CookBookAI trên Spark

Dự án đích `cookbookai-1cf04`, Firestore `(default)`. Đây là bộ mã cục bộ. Chưa triển khai, chưa sao lưu dữ liệu thật và chưa xóa 10 bản QA. Giữ nguyên gói Spark, App Check, Play Integrity, dấu vân tay SHA-256 và keystore. Không cần Cloud Functions, Blaze hoặc phương thức thanh toán.

## 1. Chuẩn bị và kiểm tra cục bộ

Giải nén vào thư mục mới và mở PowerShell tại nơi có `firebase.json`. Dùng Node 26.15.1 và npm 11.21.3 như lần thử này. Hai công cụ hiện yêu cầu Node từ 22.12 trở lên. Máy quản trị cần Firebase CLI và JDK 21 trở lên để thử Emulator. Máy Android không cần Node. Tệp cấu hình chỉ khai báo Rules và Emulator.

```powershell
node --version
npm.cmd --version
npm.cmd ci --prefix admin-backend --ignore-scripts
npm.cmd ci --prefix qa-tools --ignore-scripts
npm.cmd audit --prefix admin-backend
npm.cmd audit --prefix qa-tools
node --test admin-backend/delete-hidden.test.js
firebase.cmd emulators:exec --project demo-cookbook-test --only firestore "node --test qa-tools/emulator.test.js"
```

Phiên thử tách biệt trên 127.0.0.1 cổng 8787. Không trỏ công cụ thật vào Emulator. Khi chỉ dọn QA ở mục 3, cần riêng `qa-tools` và Google Cloud CLI. Khi chỉ xử lý yêu cầu Android, cần riêng `admin-backend`. Các bài thử tích hợp cần cả hai.

### Cơ chế bảo vệ

- Ứng dụng kiểm tra Admin qua `admins/{uid}.role`. Rules xác minh lại từng lần ghi. Tài khoản thường không được tự cấp quyền, xóa món, xóa nhóm, sửa kết quả hoặc tạo yêu cầu quản trị. Quyền người dùng xóa đánh giá của chính mình giữ nguyên.
- Admin có thể thêm món, sửa, ẩn, khôi phục, thêm thể loại, sửa mô tả và chuyển món. Thêm món hoặc chuyển sang nhóm tùy chỉnh cần đúng `loaiId` và `loai`. Món cũ chỉ có tên vẫn được đọc và được giữ nguyên nếu không chuyển nhóm. Không có tác vụ di chuyển dữ liệu hàng loạt. Tên sáu nhóm mặc định được bảo vệ.
- Android gửi yêu cầu có phiên bản lên `yeu_cau_spark/{id}` để xóa món đã ẩn, xóa nhóm trống hoặc đổi tên nhóm trống. Sau 15 phút yêu cầu hết hiệu lực. Ứng dụng không có quyền trực tiếp hoàn tất các thao tác này. Chỉ chạy công cụ trên máy quản trị sau khi xác nhận. Không có tác vụ nền. Yêu cầu đã xử lý hoặc hết hạn còn lại để đối chiếu.
- Các món mẫu không được xóa. Chỉ nhận món có ID cloud_ và 20 ký tự chữ số tự sinh. Món xóa thành công có dấu `mon_da_xoa/{ma}` ngăn tái tạo ID. Đánh giá mới bị chặn sau khi ẩn hoặc xóa. Khi thêm món mẫu mới vào APK, cập nhật danh sách 36 ID trong hàm `sample` của Rules.
- [Firestore Rules](https://firebase.google.com/docs/firestore/security/rules-conditions) chỉ đọc được đường dẫn xác định. Rules không thể quét toàn bộ đánh giá hoặc tìm mọi món cùng thể loại. Android kiểm tra yêu thích, lịch sử của tài khoản trên máy trước khi gửi. Bộ nhớ riêng trên máy khác và các thay đổi cục bộ sau khi gửi không thể được kiểm chứng từ Firestore. Không xóa nếu cần bảo đảm không còn tham chiếu trên mọi thiết bị.
- Công cụ kiểm tra cả món công khai và ẩn theo tên và ID nhóm, nhóm trùng tên, dữ liệu con, tài liệu tổng hợp và đánh giá theo cấu trúc ứng dụng. [Xóa một tài liệu không xóa tài liệu con](https://firebase.google.com/docs/firestore/manage-data/delete-data). Việc liệt kê bộ sưu tập con nằm ngoài khóa giao dịch. Tạm dừng các tiến trình nhập dữ liệu đặc quyền khi kiểm tra. Liên kết ở cấu trúc khác cần được rà soát riêng. Rules không bảo đảm duy nhất tên nhóm nếu hai Admin tạo cùng lúc.
- [Admin SDK dùng IAM và bỏ qua Rules](https://firebase.google.com/docs/firestore/security/get-started). Chỉ dùng [ADC](https://cloud.google.com/docs/authentication/provide-credentials-adc) của người vận hành được ủy quyền có quyền đọc, liệt kê và ghi cần thiết. Không nhúng khóa trong ứng dụng hay gửi thông tin đăng nhập. Quyền Admin trong app không tự cấp quyền IAM.

## 2. Đưa bản Spark vào dùng sau khi được xác nhận

### 2.1. Chỉ triển khai Rules

Lưu nội dung Rules đang chạy ra tệp riêng từ Firebase Console. Kiểm tra bản sao lưu dữ liệu hiện hành và mọi collection phát sinh. So sánh toàn bộ tệp với bản đang dùng vì đường dẫn không khớp sẽ bị từ chối. Chỉ triển khai sau khi chủ dự án cho phép. Hạn chế ghi trong thời gian chuyển bản. Admin bản cũ cần cập nhật APK để liên kết nhóm tùy chỉnh. Rules cũ có thể từ chối trường `loaiId` và yêu cầu mới.

```powershell
firebase.cmd login
firebase.cmd projects:list
firebase.cmd deploy --only "firestore:rules" --project cookbookai-1cf04
```

Không dùng lệnh triển khai toàn dự án. Nếu cần dừng, ngừng chạy công cụ và đối chiếu các thay đổi schema trước khi khôi phục Rules cũ. Khôi phục Rules không khôi phục tài liệu đã xóa. Xem [quản lý Rules](https://firebase.google.com/docs/rules/manage-deploy).

### 2.2. Xử lý một yêu cầu của Admin

1. Vào Quản lý món ăn → Đã ẩn → chi tiết → Xóa vĩnh viễn. Với thể loại, chuyển toàn bộ món cần giữ sang nhóm khác, kể cả món ẩn. Sau đó dùng Xóa hoặc sửa tên. Kiểm tra đúng tên và chọn Sao chép mã. Đóng hộp thoại không hủy yêu cầu.
2. Mở PowerShell tại thư mục gói, nhập mã 20 ký tự. Preview chỉ đọc, tạo tệp mới có phiên bản và nội dung đối tượng. Bản sao JSON là định dạng riêng của công cụ. Giữ ngoài kho mã và thư mục đồng bộ. Không dùng để nhập trực tiếp bằng gcloud.

```powershell
gcloud auth application-default login
$id = Read-Host "Mã yêu cầu trên Android"
if ($id -cnotmatch '^[A-Za-z0-9]{20}$') { throw "Mã không hợp lệ" }
$copy = Join-Path $HOME ("cookbook-spark-" + $id + ".json")
node admin-backend/index.js preview cookbookai-1cf04 "$id" "$copy"
if ($LASTEXITCODE -ne 0) { throw "Dừng xử lý." }
Get-Content -Raw -Encoding UTF8 -LiteralPath $copy
```

3. Đối chiếu dự án, UID, tên, ID, trạng thái, phiên bản và hành động. Chỉ khi người có thẩm quyền xác nhận chính xác thao tác này, chạy trong cùng phiên PowerShell.

```powershell
node admin-backend/index.js apply cookbookai-1cf04 "$id" "$copy" "XAC-NHAN-$id"
```

Công cụ kiểm tra lại quyền, hạn, phiên bản và toàn bộ bản sao rồi thực hiện một giao dịch. Kết quả `deleted` hoặc `renamed` được ghi vào yêu cầu. Nếu kết quả đã có, thao tác không lặp lại. Mã `linked` có liên kết hoặc trùng tên, `changed` dữ liệu thay đổi, `expired` quá hạn, `denied` thiếu quyền, `invalid` sai dữ liệu hoặc bản QA, `missing` không tìm thấy. Trường hợp bị chặn không cập nhật Firestore, xem lý do ở PowerShell. Nếu mất kết nối, kiểm tra lại yêu cầu và tài liệu trước mọi thao tác khác.

## 3. Dọn đúng 10 bản QA một lần

### 3.1. Kiểm tra quyền và xuất bản sao

Dùng một cửa sổ PowerShell mới tại thư mục đã giải nén. Tài khoản phải có quyền IAM đọc, liệt kê và xóa tài liệu cần xử lý trong dự án đích. Vai trò Admin trong ứng dụng và lệnh `firebase login` không thay thế quyền này. Nếu máy có thiết lập dịch vụ xác thực khác, kiểm tra tài khoản ADC đang dùng trước khi tiếp tục. Không đưa Firebase Admin SDK vào APK.

```powershell
gcloud auth application-default login
$backup = Join-Path $HOME ("cookbook-qa-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".json")
node qa-tools/cleanup.js preview cookbookai-1cf04 "$backup"
if ($LASTEXITCODE -ne 0) { throw "Dừng. Không chạy apply." }
$qa = Get-Content -LiteralPath $backup -Raw -Encoding UTF8 | ConvertFrom-Json
$qa.docs.Count
$qa.docs | ForEach-Object { $_.path }
```

Preview chỉ đọc Firestore và tạo một tệp JSON mới trên máy. Nó không ghi đè bản sao cũ. Bản sao chứa dữ liệu cùng phiên bản cập nhật của từng tài liệu, bao gồm timestamp đến nano giây. Đây là bản lưu riêng của công cụ, không phải tệp dùng với lệnh gcloud firestore import. Nên có thêm bản sao lưu của dự án trước thao tác không thể hoàn tác.

### 3.2. So khớp danh sách

| Loại | Đường dẫn chính xác hoặc quy tắc đối chiếu |
| --- | --- |
| Món QA-CookBook-R2 | `mon_an/cloud_qIUZ13puUUs7cjaysecL` |
| Món QA-CookBook-R2-Admin | `mon_an/cloud_sBHFwPKcJ3kaWOc7Le8X` |
| Món QA-CookBook-231226-1302 | `mon_an/cloud_tlqGGJfNzVSMbbcnkvtp` |
| Đánh giá R2-Admin | `danh_gia_cong_thuc/cloud_sBHFwPKcJ3kaWOc7Le8X/nguoi_dung/{uid}` |
| Đánh giá đợt đầu | `danh_gia_cong_thuc/cloud_tlqGGJfNzVSMbbcnkvtp/nguoi_dung/{uid}` |
| Thể loại | `the_loai/h9a62q1WEMIMCYeYkSnz` |
| Đề xuất R2 | `de_xuat_mon_an/MLciHkjL1PqDpuyYdJZT` |
| Đề xuất đợt đầu | `de_xuat_mon_an/q6O1nmSdMIJm7iS0iE2Z` |
| Phản hồi R2 | `phan_hoi/VJN4gSXotObB08hCm48Y` |
| Phản hồi đợt đầu | `phan_hoi/Ss7GUZuRIW6RyKGsQrPg` |

Hai UID đầy đủ phải giống nhau, kết thúc bằng 51I82, trùng khóa tài liệu và trường uid. Hai đánh giá phải là 4 sao, nội dung chính xác lần lượt là QA-CookBook-R2 và QA-CookBook-231226-1302. Chỉ có một đánh giá trên mỗi món này. Món QA-CookBook-R2 không có đánh giá. Ba món phải đang ẩn. Thể loại QA không được có món khác liên kết theo tên hoặc loaiId. Hai đề xuất đã duyệt và hai phản hồi đã xử lý. Nếu một điều kiện không đúng, không sửa bản sao để ép chạy.

### 3.3. Chỉ khi đã đối chiếu đủ 10 bản

Đóng các phiên đang sửa nhóm dữ liệu này. Tạm dừng nhập dữ liệu từ các dịch vụ có quyền ghi vào nhóm QA trong suốt quá trình. Việc liệt kê các bộ sưu tập con bằng `listCollections()` diễn ra ngoài phạm vi khóa giao dịch. Không bấm xóa riêng từng món QA trong ứng dụng. Giữ nguyên cửa sổ PowerShell và biến `$backup`. Lệnh sau là bước duy nhất xóa dữ liệu thật trong quy trình dọn QA.

```powershell
node qa-tools/cleanup.js apply cookbookai-1cf04 "$backup" XOA-DUNG-10-QA
```

Công cụ dùng danh sách trong mã, không sử dụng đường dẫn do tệp sao lưu chỉ định để chọn mục xóa. Công cụ đọc lại dữ liệu trong một giao dịch, so sánh toàn bộ nội dung và thời điểm cập nhật với bản sao, kiểm tra liên kết rồi mới xóa. Không có thao tác xóa theo tiền tố, đệ quy, xóa tài khoản hay xóa từng phần. Không tạo thêm bản đánh dấu trong đợt dọn này. Sau commit, công cụ kiểm tra lại 10 đường dẫn và cần báo còn 0.

- Nếu thiếu quyền, dừng và nhờ người phụ trách dự án chạy bằng tài khoản đã được cấp quyền. Không mở quyền xóa đại trà trong Rules.
- Nếu dữ liệu thay đổi, dừng để đối chiếu thủ công. Không chạy tiếp với bản sao khác khi chưa xác minh thay đổi.
- Nếu mất kết nối trong lúc commit hoặc đọc lại, kiểm tra 10 đường dẫn trong Console trước khi quyết định bước tiếp theo. Không tự động chạy lại. Bản đã xóa chỉ có thể khôi phục từ bản sao phù hợp.
- Lịch sử và yêu thích trong SharedPreferences không bị công cụ này thay đổi.


