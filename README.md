# Smart Campus · Android RC1

Bản thử nghiệm nội bộ của ứng dụng đặt phòng. Tag `v1.0.0-rc1` dùng cho cả app Android và backend. APK Debug cần kết nối đến API trên máy chạy Node.js và MySQL.

## Chạy thử cùng nhóm

1. Một thành viên khởi động [backend](backend/README.md) và MySQL. Nếu đã có database, giữ nguyên dữ liệu và tệp cấu hình cục bộ. Từ thư mục `backend`, chạy `npm install` rồi `npm run dev`.
2. Mở ứng dụng trên điện thoại cùng Wi-Fi. Nếu Android hỏi quyền mạng cục bộ, cho phép để kết nối tới laptop.
3. Tại **Log In**, nhấn **Server** bên dưới biểu mẫu. Nhập IP của laptop hoặc dán URL ở dòng **Phone on same Wi-Fi** trong terminal, rồi nhấn **Test & save**.
4. Đăng nhập bằng tài khoản thử nghiệm. Ứng dụng lưu địa chỉ trên thiết bị sau khi kiểm tra thành công. Để đổi mạng hoặc máy chủ, đăng xuất rồi mở lại **Server**.

| Thiết bị | Cấu hình |
| --- | --- |
| Điện thoại thật | IPv4 nội bộ của laptop chạy API. Cổng mặc định là 3000. |
| Android Emulator trên cùng laptop | **Use Android Emulator** → **Test & save** để dùng `10.0.2.2:3000`. |
| Thiết bị đã cấu hình ADB reverse | `127.0.0.1:3000` sau khi chạy `adb reverse tcp:3000 tcp:3000`. |

Nếu không kết nối được, mở URL trên dòng **Phone on same Wi-Fi** rồi thêm `/health` trên trình duyệt điện thoại. Kiểm tra IP, cổng và quyền truy cập mạng nội bộ. Nếu không xác minh được phiên cũ, nhấn **Log out** để đổi địa chỉ. Bản này dùng HTTP trong mạng tin cậy. Chỉ dùng tài khoản thử nghiệm.

## Build Android

Mở thư mục gốc trong Android Studio, cài Android SDK 37, đồng bộ Gradle rồi chạy cấu hình `app`. Hoặc dùng JDK 21 và Gradle Wrapper từ thư mục gốc.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

APK ở `app/build/outputs/apk/debug/app-debug.apk`, hỗ trợ Android 7.0 trở lên. Bản Debug do các máy khác nhau ký có thể không cài đè lên nhau. Nếu muốn giữ dữ liệu cục bộ, hãy build tiếp bằng máy và khóa ký đã dùng trước đó.
