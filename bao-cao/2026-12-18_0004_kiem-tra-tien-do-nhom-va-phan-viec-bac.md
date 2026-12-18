# Báo cáo: Kiểm tra tiến độ nhóm và phần việc hiện tại của Bắc

- **Thời gian:** 2026-12-18 00:04
- **Yêu cầu:** Sau khi cập nhật project BlueMoon, xem các thành viên đã làm đến đâu và Bắc đang làm được phần nào.

## Trạng thái kho mã nguồn
- Nhánh hiện tại: `Bắc`, HEAD `fd12db0` – đã merge `origin/develop` mới nhất vào nhánh `Bắc`.
- Trong `origin/develop` mới nhất có các commit mới: `1909119` (merge sync-core-models), `3a12160` (đồng bộ thuộc tính/phương thức cho 3 model E2), `927b847`/`423a614` (UI auth/dashboard), `5cc1b51` (cập nhật 16 ảnh UI Figma).

## Tiến độ từng thành viên
### 1. Lê Trần Mạnh Tiến (PM / Core & E1, E5, E8)
- Đã có Core Scaffolding: `pom.xml` (JavaFX 17, MySQL Connector 8.4, jBCrypt, Apache POI), 9 model (`User`, `AuditLog`, `HoKhau`, `NhanKhau`, `BienDongNhanKhau`, `KhoanThu`, `KyThu`, `PhieuThu`, `NopTien`), 4 utils (`MysqlConnection`, `PasswordUtil`, `SessionManager`, `ExcelExporter`), `AuditLogService` (đã có `ACTION_CANCEL`, overload `log(Connection conn, ...)`), `database/bluemoon_schema.sql`, `db.properties.example`, `Launcher.java`, `Main.java`, `test/CoreSmokeTest.java`.
- Đã đồng bộ thêm thuộc tính/phương thức hỗ trợ cho model E2 (`HoKhau.soNhanKhau/isDangO/toAuditJson`, `NhanKhau.isDangCuTru/isChuHo/toAuditJson`, `BienDongNhanKhau.isNgayHopLe/toAuditJson`).
- Chưa có: `models/CongNoItem.java`, `AuthService`/`AuthController`, các Service/Controller nghiệp vụ E1/E5/E8 (hiện `Main.java` mới là luồng demo UI, dữ liệu mẫu tĩnh).

### 2. Mai Anh Tuấn (UI/UX & Frontend)
- Đã cập nhật 16 ảnh thiết kế UI trong `docs/diagrams/3.2_ui_figma` và làm lại `src/application/application.css`.
- Đã có 5 FXML: `LoginView.fxml`, `RegisterView.fxml`, `MainLayout.fxml`, `ProfileView.fxml`, `DashboardView.fxml`; `Main.java` (444 dòng) điều hướng shell, đăng nhập/đăng ký demo, bảng giao dịch mẫu cứng; các FXML chưa có `fx:controller` (đang nối sự kiện bằng `fx:id` trong `Main.java`).
- Chưa có FXML cho `hokhau`, `nhankhau`, `khoanthu`, `thuphi` (`KhoanThuView`, `KyThuView`, `ThuPhiView`, `CongNoView`, các dialog), `thongke`, `admin`; chưa nối DB/Service thật.

### 3. Nguyễn Hoàng Hải (Backend E2 & CSDL)
- Model E2 đã được đồng bộ hàm hỗ trợ (qua commit của PM).
- Chưa có `HoKhauService`, `NhanKhauService`, `HoKhauController`, `NhanKhauController`, FXML E2; các thư mục `src/views/hokhau`, `src/views/nhankhau` còn `.gitkeep`.
- Chưa thấy commit riêng của Hải trên các nhánh hiện có.

### 4. Nguyễn Hoàng Thái Sơn (QA/Tester)
- Trong repo hiện chỉ có `test/CoreSmokeTest.java` (của Core); chưa có bộ test Service tự động, Test Plan/Case, báo cáo kiểm thử hoặc danh sách Issue.
- Chưa thấy commit riêng của Sơn trên các nhánh hiện có.

### 5. Nguyễn Bá Bắc (bạn – Backend E3/E4 & Kế hoạch)
- **Phần tài liệu:** đã hoàn tất chỉnh sửa `docs/diagrams/3.2_NguyenBaBac.docx` + 6 `.drawio` + 6 `.png` theo góp ý, `Chốt_Quy_Tắc_Pha4.docx` và `Phân-Công-cv-Pha4.docx`; đã tạo `NHAT_KY_SU_DUNG.md`, `bao-cao/`. Các thay đổi này đang ở working tree `Bắc` (chưa commit/push/PR).
- **Phần mã nguồn Pha 4:** chưa bắt đầu. Hiện `src/services` chỉ có `AuditLogService`, `src/controllers` trống, `src/views/khoanthu` và `src/views/thuphi` trống; chưa có `CongNoItem`, `KhoanThuService/Controller`, `ThuPhiService/Controller`.

## Bắc có thể làm ngay
1. Commit/push/PR phần tài liệu Phần 3.2 (thư mục `docs/diagrams`, báo cáo, nhật ký) để hoàn tất bàn giao.
2. GĐ0: tạo `db.properties` từ `db.properties.example`, nạp `database/bluemoon_schema.sql` và chạy `test/CoreSmokeTest` (đủ 5/5) + `Launcher`; phối hợp PM đưa `models/CongNoItem.java` vào nhánh `chore/sync-core-models` (hiện chưa có).
3. GĐ2 – Release 1: tách nhánh `feature/e3-khoanthu-kythu` và `feature/e4-thuphi` từ `develop`; viết trước tầng Service độc lập UI:
   - `KhoanThuService`: CRUD khoản thu/đợt tự nguyện, `lapKyThu` (snapshot đơn giá/diện tích), `tinhPhi` BigDecimal, `xuatThongBaoThu` gọi `ExcelExporter.exportTable(...)`.
   - `ThuPhiService`: `recordPayment`, `generateReceiptNumber`, `cancelPayment` (chỉ hủy `DA_HUY`, `AuditLogService.ACTION_CANCEL`, không có `suaKhoanNop`/`adjustPayment`), xuất biên lai.
4. Controller/FXML: chờ Tuấn bàn giao FXML `khoanthu`/`thuphi`; trong lúc chờ có thể viết Controller/validate theo đặc tả, thống nhất trước `fx:id` với Tuấn và dùng gói phẳng `controllers`.
5. GĐ3 – Release 2: làm `CongNoItem`, `getCongNo` (chỉ cộng giao dịch `HOP_LE`, loại trừ `DA_HUY`) và `xuatExcelCongNo`; đối chiếu số liệu mẫu kỳ T11/2026 (bắt buộc 7.354.800 VNĐ + tự nguyện 1.000.000 VNĐ = 8.354.800 VNĐ).

## Ghi chú
- Lượt này chỉ đọc/đối chiếu trạng thái repo, không chỉnh sửa mã nguồn hay tài liệu chuyên môn.
- Đã tạo báo cáo này và cập nhật `NHAT_KY_SU_DUNG.md`; chưa commit/push theo quy trình.
