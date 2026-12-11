# IT3180 - Nhóm 21: Phần mềm Quản lý và Thu phí Chung cư BlueMoon (v1.0)

## 1. Thông tin chung
- **Học phần:** IT3180 – Nhập môn Công nghệ phần mềm
- **Đề tài:** Phần mềm quản lý cư dân và thu phí chung cư BlueMoon
- **Công nghệ:** Java Desktop (JavaFX) + MySQL Server (JDBC)
- **Thành viên Nhóm 21:**
  - Lê Trần Mạnh Tiến (Trưởng nhóm)
  - Nguyễn Bá Bắc
  - Nguyễn Hoàng Thái Sơn
  - Nguyễn Hoàng Hải
  - Mai Anh Tuấn

## 2. Yêu cầu môi trường (Setup trước khi code)
- **JDK:** Java 17 hoặc 21
- **JavaFX SDK:** Tương ứng phiên bản JDK
- **CSDL:** MySQL Server 8.x (hoặc XAMPP / phpMyAdmin)
- **IDE:** IntelliJ IDEA / Eclipse / VS Code
- **Quản lý phiên bản:** Git

## 3. Cấu trúc thư mục
- `src/application/` – Điểm khởi chạy ứng dụng (`Main.java`, CSS)
- `src/models/` – Các lớp thực thể dữ liệu (Model)
- `src/views/` – Các file giao diện `.fxml`
- `src/controllers/` – Các lớp xử lý sự kiện và điều khiển (Controller)
- `src/services/` – Các lớp kết nối và truy vấn MySQL
- `database/` – Script khởi tạo bảng `.sql` và dữ liệu mẫu
- `docs/` – Tài liệu dự án (Charter, WBS, SRS, SDD, Test)
- `test/` – Mã nguồn kiểm thử đơn vị (Unit Test)

## 4. Quy trình làm việc với Git (Bắt buộc)

### Lần đầu tải dự án về máy
```bash
git clone [https://github.com/LetrANjqk/IT3180-Nhom21-Project_BlueMoon.git](https://github.com/LetrANjqk/IT3180-Nhom21-Project_BlueMoon.git)
cd IT3180-Nhom21-Project_BlueMoon
git checkout develop
```

### Quy trình thực hiện mỗi đầu việc (Task / Issue)
1. Chuyển về `develop` và kéo code mới nhất:
   ```bash
   git checkout develop
   git pull origin develop
   ```
2. Tạo nhánh riêng theo tính năng đang làm (không code trực tiếp trên `main` hoặc `develop`):
   ```bash
   git checkout -b feature/<ten-chuc-nang>
   ```
   *Ví dụ:* `feature/us01-dang-ky`, `feature/us04-ho-khau`, `fix/tinh-phi-dich-vu`
3. Code / cập nhật tài liệu, sau đó commit và đẩy nhánh lên GitHub:
   ```bash
   git add .
   git commit -m "feat: mo ta ngan gon noi dung vua lam"
   git push -u origin feature/<ten-chuc-nang>
   ```
4. Lên GitHub mở **Pull Request (PR)** từ nhánh `feature/...` vào **`develop`**, gắn Trưởng nhóm làm **Reviewer** để duyệt và gộp code.

### Quy ước tiền tố Commit
- `feat:` Thêm tính năng mới
- `fix:` Sửa lỗi
- `docs:` Cập nhật tài liệu
- `refactor:` Tái cấu trúc mã nguồn
- `test:` Thêm hoặc sửa kiểm thử
- `chore:` Cấu hình dự án, thư mục, thư viện

## 5. Quy tắc chung
- Không push trực tiếp lên nhánh `main` (đã khóa bảo vệ).
- Không đẩy các file cấu hình máy cá nhân, file mật khẩu CSDL hoặc thư mục build (`.idea/`, `target/`, `out/`) lên repo.
- Cập nhật trạng thái thẻ công việc tương ứng trên tab **Projects** (`Todo` → `Review` → `Done`) khi bắt đầu làm và khi tạo PR.
