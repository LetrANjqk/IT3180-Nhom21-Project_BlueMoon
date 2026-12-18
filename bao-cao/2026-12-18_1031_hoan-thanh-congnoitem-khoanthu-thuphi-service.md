# Báo cáo: Hoàn thành CongNoItem + KhoanThuService + ThuPhiService (E3, E4)

- **Thời gian:** 2026-12-18 10:31
- **Yêu cầu:** Bắt đầu phần mã nguồn Bắc phụ trách (E3, E4 – UC08–UC12) và tổng hợp báo cáo để gửi PM (Tiến).

## 1. Các tệp mã nguồn đã tạo

| Tệp | Nội dung |
| :--- | :--- |
| `src/models/CongNoItem.java` | DTO công nợ trong gói `models` theo đúng Mục 5.2 tài liệu 3.2: 8 thuộc tính `maCanHo`, `tenChuHo`, `soDienThoai`, `tenKhoanThu`, `soTienPhaiNop`, `soTienDaNop`, `soTienConThieu`, `soNgayQuaHan`; constructor 8 tham số + getters/setters. |
| `src/services/KhoanThuService.java` | UC08, UC09, UC10: `getAllKhoanThu()`, `getKhoanThuById(id)`, `createKhoanThuBatBuoc(kt, userId)`, `updateDonGia(id, donGiaMoi, ngayHieuLuc, userId)`, `createDotTuNguyen(dot, userId)`, `lapKyThu(thang, nam, hanNop, ghiChu, userId)`, `getKyThuByMonth(thang, nam)`, `tinhPhi(donGia, dienTich)`, `xuatThongBaoThu(kyThuId, outputFile)`. |
| `src/services/ThuPhiService.java` | UC11, UC12: `getPhieuThuCanThu(hoKhauId)`, `getDotTuNguyenDangMo(hoKhauId)`, `getCongNo(kyThuId, khoanThuId, trangThai)`, `recordPayment(...)`, `generateReceiptNumber(ngayNop)`, `cancelPayment(nopTienId, lyDo, userId)`, `xuatExcelCongNo(rows, outputFile)`. |

Toàn bộ chữ ký phương thức bám theo Mục 5.4 tài liệu `docs/diagrams/3.2_NguyenBaBac.docx` và quy tắc `Chốt_Quy_Tắc_Pha4.docx`.

## 2. Quy tắc nghiệp vụ đã áp dụng
- **Không sửa trực tiếp số tiền đã thu:** không có `suaKhoanNop()`/`adjustPayment()`; chỉ có `cancelPayment()` chuyển `nop_tien.trang_thai = 'DA_HUY'`, bắt buộc `ly_do_dieu_chinh`, tính lại `phieu_thu.so_tien_da_nop` + `trang_thai` từ tổng giao dịch `HOP_LE` trong **cùng Transaction**, ghi Audit Log `AuditLogService.ACTION_CANCEL` (`CANCEL`) kèm `giaTriTruoc`/`giaTriSau`/`lyDo`.
- **Tiền tệ & diện tích:** dùng `BigDecimal`, `tinhPhi()` = `multiply()` + `setScale(0, RoundingMode.HALF_UP)`; không dùng `float`/`double`.
- **UC08/UC09:** kiểm tra trùng `ten_khoan_thu`/`ma_khoan_thu`; bắt buộc `don_gia > 0`, tự nguyện `don_gia = 0` và `ngay_ket_thuc >= ngay_hieu_luc`; tự sinh mã duy nhất khi bỏ trống (`KT-xxxx` / `TN-xxxx`); `updateDonGia()` chỉ cập nhật `khoan_thu` nên không làm thay đổi phiếu thu kỳ cũ (snapshot).
- **UC10:** `lapKyThu()` kiểm tra tháng 1–12 và trùng `(thang, nam)` → `IllegalStateException("Kỳ thu tháng này đã tồn tại")`; lấy hộ `DANG_O` × khoản thu `BAT_BUOC` + `DANG_AP_DUNG`; lưu snapshot `don_gia_ap_dung`, `dien_tich_ap_dung`, `so_tien_phai_nop`, `trang_thai = 'CHUA_NOP'` trong 1 Transaction + Audit Log `log(conn, ...)`.
- **UC10/UC12 xuất Excel:** gọi tĩnh `ExcelExporter.exportTable(...)` (UTF-8, `File null` → `IllegalArgumentException`), ghi Audit Log `EXPORT`; định dạng tiền `1.234.567`, hạn nộp `dd/MM/yyyy`; không dùng thư viện PDF.
- **UC11:** `recordPayment()` khóa phiếu thu bằng `SELECT ... FOR UPDATE`, kiểm tra `0 < soTienNop <= soTienConThieu` (vượt → `IllegalArgumentException` kèm số còn thiếu), phiếu đã nộp đủ → `IllegalStateException`; tự nguyện `phieuThuId = NULL`, `soTienNop > 0` và kiểm tra khoản thu là `TU_NGUYEN`; sinh mã biên lai duy nhất `BL-yyyyMM-xxxx` (tăng theo MAX số hiện có trong tháng); cập nhật phiếu thu + Audit Log trong cùng Transaction.
- **UC12:** `getCongNo()` chỉ lấy phiếu chưa hoàn thành (`so_tien_da_nop < so_tien_phai_nop`, `CHUA_NOP`/`NOP_MOT_PHAN`, khoản `BAT_BUOC`), loại trừ hoàn toàn đợt tự nguyện; `soNgayQuaHan = max(0, today − han_nop)`; validate trạng thái lọc chỉ nhận `CHUA_NOP`/`NOP_MOT_PHAN`.
- **Bảo mật SQL:** 100% câu lệnh dùng `PreparedStatement`; kết nối qua `MysqlConnection.getConnection()`.
- **Audit Log:** ghi cho CREATE/UPDATE/CANCEL/EXPORT; thao tác ghi nhiều bảng dùng overload `log(Connection conn, ...)` trong cùng Transaction. Với 2 hàm xuất không có tham số `userId`, Service lấy người dùng hiện tại từ `SessionManager` (nếu chưa có phiên thì fallback về tài khoản `TRUONG_BQT` đang hoạt động để vẫn ghi log).

## 3. Kết quả kiểm thử
- Biên dịch dự án: `mvn -o compile` → **EXIT 0**.
- Bộ tự kiểm thử Service chạy trực tiếp với MySQL (`bluemoon_db` nạp sạch từ `bluemoon_schema.sql`): **26/26 PASS**, gồm:
  - `KhoanThuService`: đọc danh mục, tạo khoản thu bắt buộc (tự sinh mã, trùng tên, dữ liệu lỗi), `updateDonGia` + Audit Log, tạo đợt tự nguyện (ràng buộc ngày, `don_gia = 0`), `lapKyThu` 12/2026 (11 hộ `DANG_O` × 3 khoản = 33 phiếu, snapshot đơn giá/diện tích đúng, chặn trùng kỳ), snapshot không đổi khi sửa đơn giá, `xuatThongBaoThu` ra `.xlsx` + Audit Log `EXPORT`.
  - `ThuPhiService`: số liệu seed kỳ 11/2026 (`BAT_BUOC` HOP_LE = 7.354.800; `TU_NGUYEN` HOP_LE = 1.000.000; `DA_HUY` = 560.000), `getPhieuThuCanThu`, `getDotTuNguyenDangMo`, `getCongNo` (lọc kỳ/khoản/trạng thái, `soNgayQuaHan`, loại trừ `DA_HUY` và tự nguyện), `generateReceiptNumber` (`BL-202612-0001`, `BL-202611-0022`), `recordPayment` nộp một phần → đủ → chặn nộp vượt/trùng, ghi nhận tự nguyện, `cancelPayment` cộng lại đúng phần còn thiếu + Audit Log `CANCEL`, `xuatExcelCongNo`.
- Sau kiểm thử đã nạp lại `database/bluemoon_schema.sql` để trả DB về dữ liệu seed gốc (3 khoản thu, 1 kỳ thu, 22 phiếu thu, 21 giao dịch); chạy lại `test/CoreSmokeTest.java` đạt **5/5 PASS**.

## 4. Tóm tắt gửi Tiến (PM)
- Đã hoàn thành trong working tree nhánh `Bắc` (chưa commit/push):
  - `src/models/CongNoItem.java` — DTO công nợ đặt trong gói `models` đúng như đã chốt; nhờ Tiến đưa vào `chore/sync-core-models` hoặc xác nhận để Bắc tạo PR.
  - `src/services/KhoanThuService.java` — xong toàn bộ Service UC08–UC10.
  - `src/services/ThuPhiService.java` — xong toàn bộ Service UC11–UC12.
- Tuân thủ `Chốt_Quy_Tắc_Pha4`: dùng `cancelPayment` (`DA_HUY` + `ACTION_CANCEL`), không có `suaKhoanNop`/`adjustPayment`; `BigDecimal`; `ExcelExporter.exportTable` tĩnh; `PhieuThu.getSoTienConThieu()`; chỉ cộng giao dịch `HOP_LE`; gói Service đúng `services`.
- **Đề nghị PM/Tiến xử lý tiếp:**
  1. Các model Core hiện **chưa có** một số phương thức hỗ trợ đã mô tả ở Mục 5.2 tài liệu 3.2: `KhoanThu.isBatBuoc()/isTuNguyen()/isDangApDung()`, `KyThu.getKyLabel()/isQuaHan()/soNgayQuaHan()`, `PhieuThu.isDaNopDu()/capNhatTrangThai()`, `NopTien.isHopLe()/isDaHuy()`. Service hiện xử lý logic tương đương nội bộ (không sửa `src/models` dùng chung theo quy tắc); nếu nhóm muốn khớp tài liệu 100% thì Tiến bổ sung đồng bộ vào core models.
  2. Chưa thể làm `KhoanThuController`/`ThuPhiController` vì Tuấn chưa bàn giao FXML E3–E4 (`KhoanThuView`, `KyThuView`, `ThuPhiView`, `CongNoView`, các dialog); các nút này trong `MainLayoutController` vẫn là placeholder. Cần chốt bảng `fx:id`/`onAction` với Tuấn trước khi ghép.
  3. Khi tạo PR cần tách theo quy ước: `feature/e3-khoanthu-kythu`, `feature/e4-thuphi`, `feature/e4-congno` (hiện code đang nằm chung working tree nhánh `Bắc`, chưa commit).

## 5. Tệp đã tạo/cập nhật
- `src/models/CongNoItem.java` (mới)
- `src/services/KhoanThuService.java` (mới)
- `src/services/ThuPhiService.java` (mới)
- `bao-cao/2026-12-18_1031_hoan-thanh-congnoitem-khoanthu-thuphi-service.md` (báo cáo này)
- `bao-cao/README.md`
- `NHAT_KY_SU_DUNG.md`

## 6. Ghi chú
- Bộ kiểm thử tạm được đặt ngoài repo (`%TEMP%\opencode\E3E4ServiceSelfTest.java`) để không lấn sang phần `test/` của Sơn; không thêm tệp test vào repo.
- Chưa commit/push; chưa tạo nhánh `feature/*` vì đang có thay đổi tài liệu chưa commit trên nhánh `Bắc`.
