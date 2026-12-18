# Báo cáo: Rà soát phần việc của Bắc sau khi đồng bộ develop và hoàn tất môi trường

- **Thời gian:** 2026-12-18 10:25
- **Yêu cầu:** Kiểm tra phần Bắc phải làm gì sau khi đã cập nhật nhánh `develop` vào nhánh `Bắc` và cài đặt môi trường chạy.

## 1. Trạng thái đã hoàn tất trong phiên hỗ trợ
- **Đồng bộ nhánh:** Đã merge `origin/develop` (`4f85791`, PR #23 `feature/app-shell-auth`) vào nhánh `Bắc` (merge commit `7500350`), không xung đột. Có thêm `AuthController`, `MainLayoutController`, `AuthService`; `MainLayout.fxml` chuyển ra `src/views/`, `DashboardView.fxml` chuyển vào `src/views/thongke/`.
- **Môi trường (GĐ 0):**
  - Cài MySQL Server 8.4.9 portable tại `%LOCALAPPDATA%\Programs\MySQL\mysql-8.4.9-winx64`, chạy cổng `3306`, tài khoản `root` / `123456`, tự khởi động cùng Windows qua shortcut Startup `BlueMoon MySQL`.
  - Import `database/bluemoon_schema.sql` vào DB `bluemoon_db` (9 bảng + dữ liệu seed).
  - Tạo `db.properties` tại thư mục gốc (đã nằm trong `.gitignore`).
- **Kiểm tra GĐ 0:**
  - `test/CoreSmokeTest.java` đạt **5/5 PASS** (ST-01 → ST-05).
  - `Launcher.java` mở được cửa sổ đăng nhập BlueMoon; đăng nhập bằng dữ liệu seed hoạt động.
  - Đối chiếu số liệu seed kỳ 11/2026: `BAT_BUOC` + `HOP_LE` = **7.354.800**, `TU_NGUYEN` + `HOP_LE` = **1.000.000**, `DA_HUY` = **560.000**; 3 khoản thu, 1 kỳ thu, 22 phiếu thu, 21 giao dịch nộp tiền.

## 2. Hiện trạng mã nguồn liên quan phần Bắc (E3, E4 – UC08–UC12)
- **Đã có từ Core/PM:** 4 model `KhoanThu`, `KyThu`, `PhieuThu`, `NopTien`; `AuditLogService` có `ACTION_CANCEL` và overload `log(Connection conn, ...)`; `ExcelExporter.exportTable(...)` tĩnh; `SessionManager`; `AuthService`/`MainLayoutController` có kiểm tra vai trò.
- **Chưa có:** `models/CongNoItem.java`; toàn bộ `KhoanThuService`, `KhoanThuController`, `ThuPhiService`, `ThuPhiController`; các FXML `KhoanThuView`, `KyThuView`, `ThuPhiView`, `CongNoView` và dialog.
- **Giao diện:** Ở `MainLayoutController`, các nút `KhoanThu`, `KyThu`, `ThuPhi`, `CongNo` đang trỏ về `createModulePlaceholder(...)` (chưa nạp FXML thật). Trên remote hiện chỉ có các nhánh UI auth/figma, chưa có nhánh FXML E3–E4/Công nợ của Tuấn.
- **Nhánh `Bắc`:** đang ahead so với `origin/Bắc` (các commit merge develop) và còn thay đổi tài liệu/báo cáo chưa commit (`docs/diagrams/`, `bao-cao/`, `NHAT_KY_SU_DUNG.md`, các file `.docx` ở thư mục gốc).

## 3. Việc Bắc cần làm (theo `Phân-Công-cv-Pha4.docx` + `Chốt_Quy_Tắc_Pha4.docx`)
### GĐ 0 – Đồng bộ Core (gần xong)
1. Chốt và bổ sung `models.CongNoItem` cùng PM (báo Tiến thêm vào `chore/sync-core-models` hoặc thống nhất vị trí trong gói `models` trước khi code UC12).
2. Commit/push/PR phần tài liệu Phần 3.2 (`docs/diagrams/`) và báo cáo/nhật ký để hoàn tất bàn giao.

### GĐ 2 – Release 1 (Must), tách nhánh từ `develop`
3. Nhánh `feature/e3-khoanthu-kythu`:
   - `src/services/KhoanThuService.java`: UC08/UC09 CRUD khoản thu bắt buộc theo diện tích (`đ/m²/tháng`) và đợt tự nguyện; kiểm tra trùng `ma_khoan_thu`/`ten_khoan_thu`; `don_gia > 0` với bắt buộc, thực thu tự nguyện `> 0`; mọi tính toán tiền/diện tích dùng `BigDecimal`.
   - UC10 `lapKyThu`: tạo `ky_thu` + sinh `phieu_thu` cho các hộ `DANG_O` trong **cùng Transaction**, lưu snapshot `don_gia_ap_dung`, `dien_tich_ap_dung`, `so_tien_phai_nop = ROUND(don_gia * dien_tich, 0)`; ghi Audit Log qua `log(Connection, ...)`.
   - Xuất thông báo thu `.xlsx` bằng `ExcelExporter.exportTable(...)` và in bằng `PrinterJob` (không dùng PDF).
   - `src/controllers/KhoanThuController.java` (gói phẳng `controllers`), nhận FXML từ Tuấn, validate form.
4. Nhánh `feature/e4-thuphi`:
   - `src/services/ThuPhiService.java`: UC11 ghi nhận nộp đủ/nộp nhiều đợt (tự nguyện `soTienNop > 0`; bắt buộc không vượt `PhieuThu.getSoTienConThieu()`); sinh `ma_bien_lai` duy nhất; cập nhật `tong_da_nop` + trạng thái `phieu_thu` trong cùng Transaction.
   - Hủy giao dịch: **chỉ** `cancelPayment()` chuyển `nop_tien.trang_thai = 'DA_HUY'`, bắt buộc `ly_do_dieu_chinh`, tính lại phiếu thu trong cùng Transaction, ghi Audit Log `AuditLogService.ACTION_CANCEL`; **không** viết `suaKhoanNop()`/`adjustPayment()`.
   - Xuất/in biên lai `.xlsx` + `PrinterJob`; `ThuPhiController` nhận FXML từ Tuấn.

### GĐ 3 – Release 2 (Should)
5. Nhánh `feature/e4-congno`: UC12 truy vấn hộ chưa nộp/nộp thiếu theo kỳ thu, khoản thu, mã căn hộ; **chỉ cộng giao dịch `trang_thai = 'HOP_LE'`**, loại trừ `DA_HUY`; hiển thị theo `CongNoItem` và xuất Excel qua `ExcelExporter.exportTable(...)`; gắn `CongNoView.fxml` khi Tuấn bàn giao.

### GĐ 4
6. Theo dõi tiến độ nhóm, xử lý Issue lỗi E3–E4 từ Sơn, đối chiếu số liệu seed (7.354.800 / 1.000.000 / 8.354.800).

## 4. Điểm chặn & phối hợp
- FXML E3–E4 (`KhoanThuView.fxml`, `KyThuView.fxml`, `ThuPhiView.fxml`, `CongNoView.fxml`, các dialog) chưa có → cần chốt bảng `fx:id`/`onAction` với Tuấn; có thể viết và tự test tầng Service trước.
- Không tự sửa `pom.xml`, `Main.java`, `src/models/*`, `src/utils/*`, `AuditLogService.java` khi chưa báo PM; riêng `CongNoItem` cần thống nhất với PM.

## 5. Ghi chú
- Lượt này chỉ đọc/đối chiếu và chạy kiểm thử môi trường; không sửa mã nguồn nghiệp vụ.
- Đã tạo báo cáo này và cập nhật `NHAT_KY_SU_DUNG.md`, `bao-cao/README.md`; chưa commit/push.
