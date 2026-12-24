# Smart Campus

Ứng dụng Android để tìm phòng, đặt lịch và duyệt yêu cầu đặt phòng. Nhóm dùng nhánh `main` để chạy thử. Mỗi người chạy MySQL và backend trên laptop của mình, sau đó mở app bằng Android Studio.

- **Lần đầu chạy trên máy này** — làm lần lượt từ bước 1 đến bước 6.
- **Đã chạy được bản cũ** — cập nhật code ở bước 1, giữ nguyên database và `backend/.env`, rồi làm từ bước 4.
- **Chỉ muốn mở lại app** — xem [Những lần chạy sau](#những-lần-chạy-sau).

Không cần tải APK hay sửa IP trong `RetrofitClient.kt`. Bạn chọn máy chạy backend ngay trên màn hình đăng nhập.

## 1. Lấy code từ GitHub

### Chưa có project

Cài Git. Mở Terminal trên macOS hoặc PowerShell trên Windows tại thư mục muốn lưu project, rồi chạy lệnh sau.

```sh
git clone --branch main https://github.com/ngohaihuyen/smart-campus-mobile.git
cd smart-campus-mobile
```

### Đã có project

Mở Terminal ở thư mục gốc của project (nơi có `app`, `backend`, `database` và `gradlew`). Chạy `git status` trước. Nếu có file đang sửa, hãy commit trên nhánh đang làm hoặc dùng `git stash push -u -m "Backup before main"` để cất tạm. Phần đã cất vẫn nằm trong `git stash list`.

```sh
git fetch origin
git switch main
git pull --ff-only origin main
```

Nếu một lệnh báo lỗi, dừng ở lệnh đó. Dùng `git branch --show-current` để kiểm tra nhánh hiện tại là `main`.

## 2. Tạo database lần đầu

Cài **MySQL Server 8** và **MySQL Workbench**. Bật MySQL Server rồi mở Workbench và kết nối tới MySQL trên máy bạn. Ghi nhớ tên tài khoản, mật khẩu và cổng kết nối để dùng ở bước 3.

**Nếu đã có database `smart_campus` của dự án, bỏ qua bước này.** Hai file dưới đây tạo bảng và thêm dữ liệu ban đầu, chỉ chạy một lần trên máy mới.

1. Trong Workbench, chọn **File → Open SQL Script** và mở [database/schema.sql](database/schema.sql).
2. Bấm nút tia sét để chạy toàn bộ file. File này tự tạo database `smart_campus`.
3. Mở [database/seed.sql](database/seed.sql) rồi chạy toàn bộ file tương tự.
4. Xem bảng kết quả cuối cùng. Nếu vừa tạo mới, bạn sẽ thấy **4 tài khoản, 5 phòng và 5 lịch đặt**.

## 3. Cấu hình backend lần đầu

Cài **Node.js 22 hoặc 24 LTS** (đã kèm npm). Mở thư mục `backend`. Nếu chưa có `.env` thì sao chép [`.env.example`](backend/.env.example) thành `.env` ngay bên cạnh.

Trên macOS, nhấn **Cmd + Shift + .** trong Finder để hiện file ẩn. Trên Windows, kiểm tra tên file là `.env`, tránh lưu thành `.env.txt`.

Mở `backend/.env` và sửa các dòng sau. Giữ nguyên các dòng còn lại trong file mẫu.

| Biến | Giá trị cần điền |
| --- | --- |
| `DB_HOST`, `DB_PORT` | Thường là `localhost` và `3306` |
| `DB_USER`, `DB_PASSWORD` | Tên tài khoản và mật khẩu MySQL đã dùng trong Workbench |
| `DB_NAME` | `smart_campus` |
| `JWT_SECRET` | Chuỗi ngẫu nhiên riêng của máy bạn, tạo bằng lệnh bên dưới |
| `ALLOWED_EMAIL_DOMAINS` | Giữ nguyên `ALLOWED_EMAIL_DOMAINS=` để đăng nhập bằng tài khoản mẫu |

Chạy lệnh này trong Terminal rồi chép kết quả vào sau dấu `=` của `JWT_SECRET`.

```sh
node -e "console.log(require('node:crypto').randomBytes(32).toString('hex'))"
```

Lưu file. Không gửi `.env` cho người khác hoặc đưa lên GitHub.

## 4. Chạy backend

Mở một tab Terminal mới ở thư mục gốc của project. Đảm bảo MySQL đang chạy.

```sh
cd backend
npm ci
npm run dev
```

`npm ci` cài thư viện theo `package-lock.json`. Chạy khi cài lần đầu hoặc khi nhóm cập nhật thư viện. Nếu backend đang chạy ở tab cũ, nhấn **Ctrl + C** trong tab đó trước khi khởi động lại.

Khi kết nối thành công, Terminal sẽ hiện các dòng tương tự ví dụ dưới đây.

```text
Connected to MySQL
Smart Campus API running:
  This laptop:       http://localhost:3000/api
  Android emulator:  http://10.0.2.2:3000/api
  Phone on same Wi-Fi: http://192.168.1.5:3000/api
```

Mở [http://localhost:3000/api/health](http://localhost:3000/api/health) trên laptop. Thấy `"success":true` là API đã sẵn sàng. **Giữ tab Terminal này chạy** trong lúc dùng app.

## 5. Mở app trong Android Studio

1. Chọn **File → Open** và mở thư mục gốc của project, nơi có `settings.gradle.kts`. Nếu project đang mở, nhấn **Sync Now** khi Android Studio yêu cầu.
2. Trong **Tools → SDK Manager**, kiểm tra đã cài **Android SDK Platform 37**. Đợi Gradle sync xong.
3. Chọn cấu hình **app**. Dùng máy ảo trong **Device Manager** hoặc cắm điện thoại Android 7.0 trở lên qua USB, bật **USB debugging** và cho phép kết nối với laptop.
4. Chọn thiết bị rồi nhấn **Run ▶**. Nếu Android hỏi quyền truy cập mạng cục bộ, chọn **Cho phép**.
5. Ở màn hình **Log In**, nhấn **Server** bên dưới ô đăng nhập và chọn theo thiết bị.

| Thiết bị | Cách kết nối |
| --- | --- |
| Máy ảo Android Studio trên laptop chạy backend | Chọn **Use Android Emulator → Test & save**. Địa chỉ mặc định là `10.0.2.2:3000`. |
| Điện thoại thật | Kết nối điện thoại và laptop vào cùng Wi-Fi. Dán địa chỉ ở dòng **Phone on same Wi-Fi** của máy bạn rồi nhấn **Test & save**. |
| Điện thoại dùng USB khi Wi-Fi chặn kết nối | Chạy `adb reverse tcp:3000 tcp:3000` trên laptop có ADB, nhập `127.0.0.1:3000` trong app rồi nhấn **Test & save**. Giữ cáp kết nối. |

`192.168.1.5` ở bước 4 chỉ là ví dụ. Nếu Terminal hiện nhiều địa chỉ, chọn IPv4 của Wi-Fi đang dùng. App lưu địa chỉ sau khi kiểm tra thành công. Khi đổi Wi-Fi hoặc đổi laptop, đăng xuất, mở **Server** và nhập lại địa chỉ mới.

## 6. Đăng nhập và thử đặt phòng

Các tài khoản trong `seed.sql` dùng chung mật khẩu thử nghiệm `CampusDemo123!`.

| Vai trò | Email | Có thể thử |
| --- | --- | --- |
| Sinh viên | `student1@example.test` hoặc `student2@example.test` | Đặt phòng tự học A101 |
| Giảng viên | `teacher@example.test` | Đặt thêm phòng dành riêng cho giảng viên như B201 |
| Quản trị viên | `admin@example.test` | Duyệt lịch, quản lý phòng và xem danh sách tài khoản |

Để thử trọn một lượt, đăng nhập bằng `student1@example.test`, vào **Facilities**, chọn A101 và đặt một giờ trống ngày mai. Đăng xuất rồi đăng nhập bằng Admin, vào **Booking → Pending** và duyệt đúng yêu cầu vừa tạo. Đăng nhập lại tài khoản sinh viên, vào **My Bookings** để kiểm tra trạng thái **Approved**.

### Khi demo trên hai điện thoại

Mỗi laptop có database riêng nên lịch đặt trên máy này sẽ không tự xuất hiện trên máy khác. Để một bạn đặt phòng và một bạn duyệt, nhóm chọn **một laptop** chạy MySQL và backend. Cả hai điện thoại cùng kết nối Wi-Fi với laptop đó và cùng nhập địa chỉ **Phone on same Wi-Fi** của máy này. Bản local dùng HTTP, chỉ thử trên mạng tin cậy với tài khoản demo.

## Những lần chạy sau

1. Bật MySQL. Nếu đã tắt backend, mở Terminal tại `backend` rồi chạy `npm run dev`.
2. Mở app đã cài trên điện thoại. Nếu vừa pull code Android mới, nhấn **Run** trong Android Studio để cập nhật app.
3. Khi IP laptop thay đổi, cập nhật lại trong **Log In → Server**. Không cần build lại chỉ để đổi IP.

## Nếu gặp lỗi

| Dấu hiệu | Cách kiểm tra |
| --- | --- |
| `Cannot connect to MySQL` | Thử kết nối trong Workbench. Kiểm tra lại tên database, tài khoản, mật khẩu và cổng trong `backend/.env`, rồi khởi động lại backend. |
| `EADDRINUSE` | Cổng 3000 đang được dùng. Kiểm tra xem backend đã chạy ở tab khác chưa. |
| **Test & save** báo không kết nối được | Trên điện thoại, mở URL ở dòng **Phone on same Wi-Fi** và thêm `/health` sau `/api`. Nếu laptop mở được nhưng điện thoại không mở được, kiểm tra IP, Wi-Fi và tường lửa hoặc thử cách USB ở bước 5. |
| Không thấy nút **Server** | Đăng xuất, kiểm tra đang ở nhánh `main` mới nhất rồi chạy lại **app** từ Android Studio. |
| Không đăng nhập được tài khoản mẫu | Kiểm tra đã chạy `seed.sql` trên đúng database, mật khẩu có dấu `!` ở cuối và `ALLOWED_EMAIL_DOMAINS=` đang để trống. |

## Kiểm thử và build APK khi cần

Xem thêm [hướng dẫn backend](backend/README.md) để chạy test API và kiểm tra đặt phòng đồng thời.

Để chạy unit test Android và build bản Debug, dùng JDK 21 và chạy lệnh sau từ thư mục gốc.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Trên Windows dùng `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`. APK nằm ở `app/build/outputs/apk/debug/app-debug.apk`. Nếu cài đè bản Debug cũ, hãy dùng cùng khóa ký để giữ dữ liệu trên thiết bị.

Mã nguồn bản RC1 được lưu ở [tag v1.0.0-rc1](https://github.com/ngohaihuyen/smart-campus-mobile/tree/v1.0.0-rc1).
