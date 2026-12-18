# Nhịp — giao diện riêng cho màn xe qua Android Auto

App Android chạy trên màn xe qua Android Auto của Google. Nhịp vẽ giao diện riêng lên toàn màn xe: tốc độ từ cảm biến xe, giờ và ngày, bài đang phát, tự đổi ngày/đêm theo xe.

## Dựng ra file APK

Chọn một trong hai cách.

**Cách 1 — Android Studio (máy tính Windows/Mac)**

1. Cài Android Studio (bản Koala trở lên).
2. File › Open › chọn thư mục `Nhip`. Chờ Android Studio tải thư viện (lần đầu vài phút).
3. Build › Build App Bundle(s) / APK(s) › Build APK(s).
4. File nằm ở `app/build/outputs/apk/debug/app-debug.apk`.

**Cách 2 — GitHub, không cần cài gì**

1. Tạo kho mới trên GitHub, tải toàn bộ thư mục `Nhip` lên.
2. Vào tab Actions, chờ việc "Dựng APK" chạy xong (khoảng 5 phút).
3. Mở lần chạy đó, tải mục `Nhip-apk` ở cuối trang, giải nén ra file APK.

## Cài vào điện thoại

1. Chép file APK vào điện thoại, mở nó, cho phép cài từ nguồn này.
2. Mở app Nhịp, bấm "Cho phép đọc bài đang phát", tìm Nhịp và bật.
3. Bật nguồn không xác định trong Android Auto (app cài tay sẽ không hiện trên xe nếu thiếu bước này):
   - Cài đặt Android Auto › kéo xuống cuối › chạm dòng Phiên bản 10 lần.
   - Dấu ba chấm › Cài đặt cho nhà phát triển › bật Unknown sources.
4. Nối điện thoại với xe. Nhịp nằm trong danh sách ứng dụng trên màn xe.

## Giới hạn của bản này

- Chạy bên trong Android Auto của Google nên cần app Android Auto trên điện thoại.
- Android Auto chỉ cho app bên thứ ba dùng mẫu giao diện được duyệt. Nhịp dùng mẫu dẫn đường để có toàn màn hình, nên không đưa lên Google Play được ở dạng này.
- Chưa có: mở app khác lên màn xe, chia màn, trợ lý giọng nói Mây. Android Auto không cho app thường làm hai việc đầu.
- Chạm trực tiếp lên nút trên màn xe cần Android Auto hỗ trợ Car API 5 trở lên; xe cũ hơn dùng các nút Phát/Dừng, Bài sau, Ngày/Đêm ở góc màn.
- Tốc độ chỉ hiện khi xe gửi dữ liệu tốc độ cho Android Auto.

## Cấu trúc mã

- `car/NhipCarAppService.kt` — điểm vào Android Auto gọi.
- `car/HomeScreen.kt` — màn chính, đọc tốc độ, các nút góc màn.
- `car/SurfaceRenderer.kt` — vẽ giao diện lên màn xe, xử lý chạm.
- `media/MediaRepo.kt` — đọc và điều khiển app nhạc đang phát.
- `MainActivity.kt` — màn hướng dẫn trên điện thoại.
