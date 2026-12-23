# Smart Campus Backend

REST API (Node.js + Express + MySQL) cho ứng dụng Android đặt phòng Smart Campus.

- **Hợp đồng API**: [docs/REST_API.md](docs/REST_API.md), sao chép từ repo `smart-campus-mobile` (nhánh `feature/api-design`).
- **Ghi chú backend** (thời gian, JWT hết hạn, chạy qua Wi-Fi, các điểm đã chốt): [docs/BACKEND_NOTES.md](docs/BACKEND_NOTES.md)
- **Database (SQL)** dùng [schema.sql](../database/schema.sql) và [seed.sql](../database/seed.sql).

## Cập nhật bản có ảnh phòng

Với database đang sử dụng, giữ nguyên `.env` và dữ liệu. Trong thư mục `backend`, chạy
`npm install` để cài `sharp` rồi khởi động lại bằng `npm run dev`. Lần đầu backend
tự tạo bảng `facility_photos` nếu thiếu. Nếu tài khoản MySQL không có quyền CREATE,
nhờ quản trị viên chạy riêng khối `CREATE TABLE IF NOT EXISTS facility_photos` trong
`database/schema.sql`. Không cần nạp lại schema hay seed.

Admin chọn ảnh tại Facilities → Add New Facility hoặc Edit Facility. Chỉ khi xác nhận lưu,
ảnh mới được gửi cùng thông tin phòng. Người dùng đã đăng nhập xem được ảnh trong danh sách
và chi tiết phòng. Sao lưu bảng `facility_photos` cùng các bảng còn lại khi di chuyển database.

## Chạy nhanh

1. Cài Node.js LTS (khuyến nghị 22 hoặc 24) và MySQL 8.
2. Với database mới, chạy `database/schema.sql` rồi `database/seed.sql` trong MySQL Workbench.
3. Trong thư mục này:

```bash
npm install
copy .env.example .env    # macOS/Linux: cp .env.example .env
# sửa DB_PASSWORD và JWT_SECRET trong .env
npm run dev               # tự khởi động lại khi sửa code
```

4. Terminal in ra địa chỉ cho laptop, emulator và điện thoại. Mở http://localhost:3000/api/health,
   thấy `"success": true` là chạy được.
5. Test API bằng `docs/REST_API.http` (VS Code REST Client / IntelliJ) hoặc import
   `SmartCampus.postman_collection.json` vào Postman. Các request Login tự lưu token.

**Không có API đăng ký** (nhóm đã bỏ `POST /api/auth/register`): tài khoản do nhà trường cấp,
khi chạy local thì xem thông tin tài khoản mẫu trong [seed.sql](../database/seed.sql).

## Endpoint

| Mã | Method | Path | Quyền |
| --- | --- | --- | --- |
| | GET | /api/health | Public |
| A02 | POST | /api/auth/login | Public |
| | GET | /api/auth/me | Đã đăng nhập |
| F01 | GET | /api/facilities?type=&operationalStatus=&sort=&page=&limit= | Đã đăng nhập |
| F02 | GET | /api/facilities/{facilityId} | Đã đăng nhập |
| F03 | GET | /api/facilities/{facilityId}/photo | Đã đăng nhập |
| B01 | GET | /api/bookings/availability?facilityId=&date= | Đã đăng nhập |
| B02 | POST | /api/bookings | STUDENT, TEACHER |
| B03 | GET | /api/bookings/my?status=&date=&page=&limit= | STUDENT, TEACHER |
| B04 | DELETE | /api/bookings/{bookingId} | Chủ booking |
| | GET | /api/notifications?since=&page=&limit= (thông báo duyệt/từ chối) | STUDENT, TEACHER |
| AD01 | GET | /api/admin/bookings?status=&date=&facilityId=&userId=&page=&limit= | ADMIN |
| AD02 | PATCH | /api/admin/bookings/{bookingId}/status | ADMIN |
| AD03 | POST | /api/admin/facilities | ADMIN |
| AD04 | PATCH | /api/admin/facilities/{facilityId} | ADMIN |
| AD05 | GET | /api/admin/users?q=&role=&page=&limit= | ADMIN |
| | DELETE | /api/admin/facilities/{facilityId} (ngừng sử dụng, không xóa dòng) | ADMIN |

Bảng đối chiếu từng mục của file draw.io (Workflow, System Architecture, ERD, API Catalog) với code: [docs/BACKEND_NOTES.md mục 7](docs/BACKEND_NOTES.md).

## Email và quyền truy cập

- Ứng dụng và API bỏ khoảng trắng ở hai đầu và chuyển email thành chữ thường. Địa chỉ dùng ký tự ASCII, tối đa 254 ký tự, tối đa 64 ký tự trước dấu @. Email sai định dạng trả HTTP 400.
- Khi thử với tài khoản có sẵn trong `seed.sql`, giữ `ALLOWED_EMAIL_DOMAINS=` trong `.env`. Chỉ tài khoản đã có trong MySQL với mật khẩu đúng mới đăng nhập được.
- Để giới hạn email theo trường, có thể đặt `ALLOWED_EMAIL_DOMAINS=usth.edu.vn,st.usth.edu.vn` rồi khởi động lại backend. Mỗi tên miền phải khớp chính xác, kể cả với Admin. Cấu hình này chặn tài khoản `@example.test`. Nếu danh sách sai định dạng, backend sẽ báo lỗi khi khởi động.
- Android dùng `data.allowedEmailDomains` từ `GET /api/health` để gợi ý khi đăng nhập. Backend kiểm tra tên miền và quyền từ MySQL trên từng yêu cầu cần xác thực. Vai trò thay đổi hoặc email không còn được phép sẽ khiến API trả HTTP 401 để ứng dụng yêu cầu đăng nhập lại.
- Sinh viên chỉ được đặt phòng `ALL`. Giảng viên được đặt cả phòng `TEACHER_ONLY`. Admin quản lý phòng và xét duyệt lịch, không đặt phòng. Thao tác vượt quyền trả HTTP 403 và giữ phiên đang đăng nhập.

Chạy `npm test` trong thư mục `backend` để kiểm tra email, JWT và quyền truy cập bằng tài khoản trong bộ nhớ, không cần kết nối MySQL.

## Kiểm thử đồng thời trên MySQL 8

Trong thư mục `backend`, chạy `npm run test:mysql` với MySQL thử nghiệm đang hoạt động.
Bộ kiểm thử đọc `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD` từ môi trường hoặc `.env`.
Có thể dùng `TEST_MYSQL_SOCKET` để kết nối qua Unix socket. Tài khoản MySQL cần quyền tạo
và xóa database thử nghiệm. Mỗi lần chạy tạo một database riêng tên `smart_campus_test_<mã ngẫu nhiên>`,
lấy cấu trúc bảng từ `../database/schema.sql` và tự xóa database đó sau khi kiểm thử.
Bộ kiểm thử tự chạy API trên cổng cục bộ ngẫu nhiên và bỏ qua `DB_NAME` của ứng dụng.

| Trường hợp | Kết quả cần đạt |
| --- | --- |
| 10 yêu cầu cùng phòng và khung giờ | 1 HTTP 201, 9 HTTP 409 `BOOKING_CONFLICT`, đúng 1 dòng trong MySQL |
| Giao một phần, bao chứa, trùng giờ quy đổi UTC | Lịch PENDING và APPROVED giữ chỗ, hai lịch sát nhau vẫn đặt được |
| Hủy hoặc từ chối | Đặt lại được khung giờ đã giải phóng |
| Cùng giờ ở hai phòng khác nhau | Cả hai yêu cầu đều nhận 201 |
| Hai Admin cùng duyệt hoặc chủ lịch hủy khi Admin duyệt | Trạng thái và thông tin xét duyệt nhất quán |
| Ngừng phòng trong khi tạo lịch | Lịch đã tạo phải xuất hiện trong cảnh báo hoặc yêu cầu bị từ chối |
| Kiểm tra chéo bảng bookings | Không có cặp lịch giữ chỗ giao nhau trong cùng phòng |
| Danh sách tài khoản Admin | Đúng quyền, trường dữ liệu, bộ lọc và phân trang, kể cả người chưa đặt phòng |

## Cấu trúc

```
src/
  server.js                 # đọc .env, kiểm tra MySQL, mở cổng, in địa chỉ LAN
  app.js                    # cấu hình Express, gắn routes
  config/db.js              # connection pool MySQL (UTC) + helper transaction
  routes/index.js           # TẤT CẢ endpoint ở một chỗ
  middleware/auth.js        # kiểm tra JWT, đọc user từ DB, phân quyền theo role
  middleware/errorHandler.js
  controllers/              # xử lý nghiệp vụ + SQL
  utils/
    http.js                 # khuôn phản hồi {success, message, data, error}
    time.js                 # RFC 3339 <-> UTC, ngày campus (Asia/Ho_Chi_Minh)
    account.js              # chuẩn hóa email, kiểm tra tên miền và vai trò
    validate.js             # kiểm tra body/query/ID/phân trang
    mappers.js              # dòng MySQL (snake_case) -> JSON (camelCase)
docs/
  REST_API.md               # hợp đồng API (từ repo Mobile)
  REST_API.http             # request mẫu (từ repo Mobile)
  BACKEND_NOTES.md          # các quyết định phía backend
```
