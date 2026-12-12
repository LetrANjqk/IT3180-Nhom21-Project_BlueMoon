# Phần mềm Quản lý và Thu phí Chung cư BlueMoon (v1.0)

Dự án Bài tập lớn học phần **Nhập môn Công nghệ phần mềm (IT3180)** – Mã lớp: **172881**  
**Đơn vị:** Nhóm 21
**Giảng viên hướng dẫn:** ThS. Nguyễn Mạnh Tuấn

---

## 1. Giới thiệu dự án & Đội ngũ thực hiện

Hệ thống ứng dụng Desktop hỗ trợ Ban quản trị chung cư BlueMoon quản lý tập trung hộ gia đình, nhân khẩu, biến động cư trú và tự động hóa quy trình lập kỳ thu, ghi nhận thu phí, theo dõi công nợ, tra cứu, thống kê và lưu vết thao tác (Audit Log).

### Danh sách thành viên Nhóm 21

| STT | Họ và tên | MSSV | Vai trò | Email |
| :-: | :--- | :-: | :--- | :--- |
| 1 | Lê Trần Mạnh Tiến | 202416620 | Trưởng nhóm (PM) & Backend Dev | `Tien.LTM2416620@sis.hust.edu.vn` |
| 2 | Nguyễn Bá Bắc | 202416420 | Kế hoạch & Backend Dev | `Bac.NB2416420@sis.hust.edu.vn` |
| 3 | Nguyễn Hoàng Thái Sơn | 202416600 | Quản lý rủi ro & QA/Tester | `Son.NHT2416600@sis.hust.edu.vn` |
| 4 | Nguyễn Hoàng Hải | 202416479 | BA & Thiết kế CSDL | `Hai.NH2416479@sis.hust.edu.vn` |
| 5 | Mai Anh Tuấn | 202416388 | UI/UX & Frontend Dev | `Tuan.MA2416388@sis.hust.edu.vn` |

---

## 2. Công nghệ & Thư viện dùng chung

- **Ngôn ngữ & Giao diện:** Java, JavaFX (`*.fxml`, `*.css`)
- **Kiến trúc phần mềm:** MVC kết hợp Service Layer và tầng tiện ích `utils`  
  `View (JavaFX) → Controller → Service Layer → Model → MySQL Database`
- **Cơ sở dữ liệu:** MySQL Server (9 bảng chuẩn 3NF, truy vấn bằng `PreparedStatement`, sử dụng kiểu `DECIMAL` / `BigDecimal` cho tiền tệ và diện tích)
- **Quản lý mã nguồn:** Git & GitHub (Git Flow)

### Thư viện bên thứ ba dùng chung (bắt buộc cài đặt đồng nhất)

| Thư viện | Mục đích sử dụng | Lớp sử dụng chính |
| :--- | :--- | :--- |
| **MySQL Connector/J** | Driver JDBC kết nối ứng dụng JavaFX với MySQL Server | `utils.MysqlConnection` |
| **jBCrypt** | Băm và xác thực mật khẩu theo thuật toán BCrypt (NFR-002) | `utils.PasswordUtil` |
| **Apache POI** | Xuất tệp Excel (`.xlsx`, UTF-8) cho báo cáo, thông báo thu, biên lai, công nợ và thống kê | `utils.ExcelExporter` |

---

## 3. Cấu trúc thư mục dự án

```text
IT3180-Nhom21-Project_BlueMoon/
├── database/
│   └── bluemoon_schema.sql   # Script tạo 9 bảng MySQL, FK, index & dữ liệu mẫu
├── docs/                     # Tài liệu dự án (Charter, WBS, Rủi ro, US, SRS, SDD)
├── src/
│   ├── application/          # Main.java, application.css
│   ├── views/                # Giao diện *.fxml, *.css: auth, hokhau, nhankhau,
│   │                         # khoanthu, thuphi, thongke, admin
│   ├── controllers/          # Auth, HoKhau, NhanKhau, KhoanThu, ThuPhi,
│   │                         # ThongKe, AdminController
│   ├── services/             # Auth, HoKhau, NhanKhau, KhoanThu, ThuPhi,
│   │                         # ThongKe, AuditLogService
│   ├── models/               # User, AuditLog, HoKhau, NhanKhau,
│   │                         # BienDongNhanKhau, KhoanThu, KyThu, PhieuThu, NopTien
│   └── utils/                # MysqlConnection, PasswordUtil,
│                             # SessionManager, ExcelExporter
└── README.md
```

---

## 4. Phạm vi chức năng phiên bản v1.0

Hệ thống gồm 6 phân hệ (15 Use Case `UC01`–`UC15`, ánh xạ 1–1 với `US-01`–`US-15`):

- **E1 – Tài khoản & Truy cập (`UC01`–`UC03`):** Đăng ký tài khoản (trạng thái mặc định `CHO_DUYET`), đăng nhập/đăng xuất, cập nhật thông tin cá nhân và đổi mật khẩu.
- **E2 – Hộ gia đình & Nhân khẩu (`UC04`–`UC07`):** Quản lý hộ gia đình, quản lý nhân khẩu (đồng bộ chủ hộ), ghi nhận biến động cư trú/tạm trú/tạm vắng và xuất báo cáo nhân khẩu `.xlsx`.
- **E3 – Danh mục khoản thu (`UC08`–`UC10`):** Cấu hình khoản thu bắt buộc theo diện tích (`đ/m²/tháng`), tạo đợt đóng góp tự nguyện, lập kỳ thu hàng tháng (lưu snapshot đơn giá và diện tích) và xuất/in thông báo thu.
- **E4 – Ghi nhận & Theo dõi thu phí (`UC11`–`UC12`):** Ghi nhận khoản nộp, sinh mã biên lai duy nhất, hủy giao dịch ghi sai kèm lý do (`DA_HUY`, không sửa trực tiếp số tiền), theo dõi hộ chưa nộp và công nợ.
- **E5 – Tra cứu & Thống kê (`UC13`–`UC14`):** Tra cứu đa tiêu chí phản hồi ≤ 2 giây (ẩn thông tin nhân khẩu chi tiết với `THU_QUY`), thống kê tình hình thu và xuất Excel.
- **E8 – Phân quyền & Vận hành (`UC15`):** Duyệt kích hoạt/khóa tài khoản, phân quyền 3 vai trò (`TRUONG_BQT`, `THANH_VIEN_BQT`, `THU_QUY`) và xem nhật ký thao tác `Audit Log` (chỉ đọc).

### Thứ tự triển khai Pha 4

1. **Release 1 (11 US mức `Must`):** `US-01`–`US-05`, `US-08`–`US-11`, `US-13`–`US-14`.
2. **Release 2 (4 US mức `Should` / `Could`):** `US-06`, `US-07`, `US-12`, `US-15`.

---

## 5. Quy trình làm việc với Git

- Không `push` trực tiếp lên nhánh `main` hoặc `develop`.
- Tạo nhánh mới từ `develop` theo quy ước: `feature/<ten-chuc-nang>`, `bugfix/<ten-loi>`, `chore/<ten-viec>`.
- Cập nhật nhánh `develop` trước khi làm việc:

```bash
git checkout develop
git pull origin develop
```

- Mở Pull Request về `develop` sau khi hoàn thành để Trưởng nhóm rà soát và duyệt gộp (merge).