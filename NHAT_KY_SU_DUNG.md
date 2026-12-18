# Nhật ký sử dụng hỗ trợ

> Tệp này ghi lại mỗi lần tôi sử dụng công cụ hỗ trợ để làm việc với dự án.
> Quy ước: mỗi lần sử dụng thêm một mục mới vào cuối tệp theo định dạng bên dưới
> và tạo thêm một bản báo cáo riêng trong thư mục `bao-cao/`.

## 2026-12-17 23:15 – Sửa tài liệu Phần 3.2 theo góp ý

- **Yêu cầu:** Xem và sửa tài liệu Phần 3.2 (`3.2_NguyenBaBac.docx` và 6 sơ đồ `.drawio`/`.png`) theo các góp ý trong ảnh; đồng thời lưu nhật ký mỗi lần sử dụng hỗ trợ.
- **Đã thực hiện:**
  - Bỏ `suaKhoanNop()` và `adjustPayment()`; chỉ giữ luồng hủy `cancelPayment()` chuyển trạng thái `DA_HUY` kèm lý do và ghi Audit Log hành động `CANCEL` (đổi từ `DELETE` sang `CANCEL`, bổ sung `CANCEL` vào Mục 5.5 và các bảng liên quan).
  - Đổi gói `controllers.khoanthu` và `controllers.thuphi` về gói phẳng `controllers`; giữ DTO `CongNoItem` trong gói `models`.
  - Sửa ngược điều kiện rẽ nhánh bảng thông điệp UC08–UC09 (Mục 3.1, dòng 7–8): `ResultSet` rỗng là chưa trùng, có bản ghi mới nghĩa trùng.
  - Thống nhất ràng buộc số tiền thực thu của đợt tự nguyện `> 0` (Mục 1.2, 3.3, Mục 5.2 và sơ đồ UC11).
  - Khớp chữ ký Core Scaffolding: `ExcelExporter.exportTable(...)` là phương thức `static` (bỏ thuộc tính `excelExporter` và `throws IOException`), đổi `soTienConThieu()` thành `getSoTienConThieu()` trong `PhieuThu`, chỉnh khai báo ngoại lệ `AuditLogService` ở Mục 5.5 (`RuntimeException`).
  - Xuất lại đủ 6 tệp ảnh PNG từ 6 tệp nguồn `.drawio` (đồng bộ nội dung với tài liệu); đổi toàn bộ đường dẫn `docs/phan-3.2/` thành `docs/diagrams/` và di chuyển thư mục tương ứng.
  - Sửa lỗi chính tả (`tiính phí` → `tính phí`, `nỗi lỗi kết nối` → `lỗi kết nối`) và sửa footer hiển thị số trang (`PAGE`/`NUMPAGES`, bật cập nhật trường khi mở).
- **Tệp đã cập nhật:**
  - `docs/diagrams/3.2_NguyenBaBac.docx`
  - `docs/diagrams/source_drawio/package_diagram.drawio`
  - `docs/diagrams/source_drawio/sequence_UC08_UC09_khoan_thu.drawio`
  - `docs/diagrams/source_drawio/sequence_UC10_lap_ky_thu.drawio`
  - `docs/diagrams/source_drawio/sequence_UC11_ghi_nhan_nop_tien.drawio`
  - `docs/diagrams/source_drawio/sequence_UC12_cong_no_excel.drawio`
  - `docs/diagrams/source_drawio/class_diagram.drawio`
  - `docs/diagrams/png/3.1_package_diagram.png`
  - `docs/diagrams/png/3.2_sequence_UC08_UC09_khoan_thu.png`
  - `docs/diagrams/png/3.3_sequence_UC10_lap_ky_thu.png`
  - `docs/diagrams/png/3.4_sequence_UC11_ghi_nhan_nop_tien.png`
  - `docs/diagrams/png/3.5_sequence_UC12_cong_no_excel.png`
  - `docs/diagrams/png/3.6_class_diagram.png`
  - `NHAT_KY_SU_DUNG.md` (tệp này)
- **Ghi chú:** Đã xuất đủ 6 ảnh PNG trong kho; phần tải lên Google Drive cần thao tác thủ công do môi trường hiện tại không có quyền/link Drive.

## 2026-12-17 23:34 – Đối chiếu `Chốt_Quy_Tắc_Pha4.docx` và cập nhật Word

- **Yêu cầu:** Đọc phần chốt quy tắc trong `Chốt_Quy_Tắc_Pha4.docx` và cập nhật tài liệu Word Phần 3.2 cho khớp.
- **Đã thực hiện:**
  - Bổ sung ghi chú hủy giao dịch dùng hằng số `AuditLogService.ACTION_CANCEL` (không dùng `DELETE`), cập nhật `cancelPayment()` trong cùng Transaction và ghi nhận giao dịch mới nếu cần.
  - Bổ sung overload `log(Connection conn, ...)` (throws `SQLException`) vào Mục 1.3 và Mục 5.5 `AuditLogService`; ghi rõ `getLogs(...)` chỉ dành cho vai trò `TRUONG_BQT` (kiểm tra qua `SessionManager.hasRole`).
  - Bổ sung quy tắc xuất `.xlsx` UTF-8 bằng Apache POI qua `ExcelExporter` và in trực tiếp bằng JavaFX `PrinterJob` (không dùng thư viện PDF) vào Mục 1.2, 3.2, Mục 5.5 và bảng đối chiếu.
  - Cập nhật biểu đồ lớp `class_diagram.drawio` (thêm overload `log(conn, ...)` cho `AuditLogService`) và xuất lại ảnh `3.6_class_diagram.png`; cập nhật ảnh nhúng tương ứng trong file Word.
  - Xác nhận các nội dung đã sửa trước đó (gói phẳng `controllers`, DTO trong `models`, `ExcelExporter.exportTable` tĩnh, `PhieuThu.getSoTienConThieu()`, đợt tự nguyện `> 0`) vẫn khớp `Chốt_Quy_Tắc_Pha4.docx`.
- **Tệp đã cập nhật:**
  - `docs/diagrams/3.2_NguyenBaBac.docx`
  - `docs/diagrams/source_drawio/class_diagram.drawio`
  - `docs/diagrams/png/3.6_class_diagram.png`
  - `NHAT_KY_SU_DUNG.md` (tệp này)

## 2026-12-17 23:41 – Đọc file phân công công việc & tạo báo cáo riêng

- **Yêu cầu:** Đọc thêm file phân công công việc; từ nay mỗi lần làm xong phải viết một bản báo cáo riêng về những gì đã làm/đã sửa.
- **Đã thực hiện:**
  - Đọc `Phân-công-cv-p3.2.docx` và `Phân-Công-cv-Pha4.docx`; đối chiếu với tài liệu Word 3.2 hiện tại (khớp phạm vi UC08–UC12, sản phẩm bàn giao, quy tắc kỹ thuật, hợp đồng Core, luồng hủy giao dịch UC11 và yêu cầu UC12).
  - Không phát sinh chỉnh sửa mới trên file Word/biểu đồ trong lượt này.
  - Tạo thư mục `bao-cao/` cùng `bao-cao/README.md` và 3 tệp báo cáo riêng cho từng lượt công việc.
- **Tệp đã tạo/cập nhật:**
  - `bao-cao/README.md`
  - `bao-cao/2026-12-17_2315_sua-tai-lieu-3.2-theo-gop-y.md`
  - `bao-cao/2026-12-17_2334_doi-chieu-chot-quy-tac-va-cap-nhat-word.md`
  - `bao-cao/2026-12-17_2341_doi-chieu-phan-cong-cong-viec.md`
  - `NHAT_KY_SU_DUNG.md` (tệp này)

## 2026-12-18 00:04 – Kiểm tra tiến độ nhóm và phần việc của Bắc

- **Yêu cầu:** Sau khi cập nhật lại project BlueMoon, xem các thành viên đã làm đến đâu và Bắc đang làm được phần nào.
- **Đã thực hiện:**
  - Kiểm tra trạng thái git/nhánh, commit gần nhất, cây mã nguồn, model/utils/services/views/tests hiện có.
  - Đối chiếu tiến độ: Tiến hoàn tất Core Scaffolding + đồng bộ model E2; Tuấn cập nhật 16 ảnh UI Figma + CSS + 5 FXML auth/dashboard (Main.java demo dữ liệu tĩnh); Hải chưa có Service/Controller E2; Sơn mới có CoreSmokeTest; Bắc đã xong tài liệu 3.2 nhưng chưa có mã nguồn Pha 4 (`CongNoItem`, `KhoanThuService/Controller`, `ThuPhiService/Controller` đều chưa có).
  - Lập danh sách việc Bắc có thể làm ngay: hoàn tất commit/PR tài liệu; GĐ0 chuẩn bị `db.properties`, chạy CoreSmokeTest/Launcher, đồng bộ `CongNoItem`; GĐ2 viết Service KhoanThu/ThuPhi; chờ FXML từ Tuấn; GĐ3 làm UC12.
- **Tệp đã tạo/cập nhật:**
  - `bao-cao/2026-12-18_0004_kiem-tra-tien-do-nhom-va-phan-viec-bac.md`
  - `bao-cao/README.md`
  - `NHAT_KY_SU_DUNG.md` (tệp này)

## 2026-12-18 10:25 – Rà soát việc của Bắc sau khi đồng bộ develop và hoàn tất môi trường

- **Yêu cầu:** Xem phần Bắc phải làm gì sau khi cập nhật nhánh `develop` vào nhánh `Bắc`.
- **Đã thực hiện:**
  - Trong phiên hỗ trợ: merge `origin/develop` (`4f85791`) vào nhánh `Bắc` (commit `7500350`, không xung đột); cài MySQL 8.4.9 portable, import `database/bluemoon_schema.sql`, tạo `db.properties`, tạo shortcut Startup `BlueMoon MySQL`; chạy `test/CoreSmokeTest.java` đạt 5/5 PASS và mở được cửa sổ qua `Launcher.java`.
  - Đối chiếu số liệu seed kỳ 11/2026: `BAT_BUOC` + `HOP_LE` = 7.354.800; `TU_NGUYEN` + `HOP_LE` = 1.000.000; `DA_HUY` = 560.000 (3 khoản thu, 1 kỳ thu, 22 phiếu thu, 21 giao dịch nộp tiền).
  - Rà soát phần việc Bắc theo `Phân-Công-cv-Pha4.docx` và `Chốt_Quy_Tắc_Pha4.docx`: còn thiếu `models.CongNoItem`, `KhoanThuService/Controller`, `ThuPhiService/Controller`, FXML E3–E4/Công nợ chưa có từ Tuấn; các nút nghiệp vụ trong `MainLayoutController` vẫn là placeholder.
  - Lập kế hoạch cụ thể cho Bắc: GĐ 0 chốt `CongNoItem` và PR tài liệu; GĐ 2 làm UC08–UC11 trên nhánh `feature/e3-khoanthu-kythu` và `feature/e4-thuphi`; GĐ 3 làm UC12 trên `feature/e4-congno`; tuân thủ quy tắc `cancelPayment`/`DA_HUY`/`ACTION_CANCEL`, `BigDecimal`, `getSoTienConThieu()`, lọc `HOP_LE`.
- **Tệp đã tạo/cập nhật:**
  - `bao-cao/2026-12-18_1025_kiem-tra-viec-bac-va-hoan-tat-moi-truong.md`
  - `bao-cao/README.md`
  - `NHAT_KY_SU_DUNG.md` (tệp này)

## 2026-12-18 10:31 – Viết CongNoItem, KhoanThuService, ThuPhiService (E3, E4)

- **Yêu cầu:** Bắt đầu phần việc mã nguồn của Bắc và lập báo cáo tổng hợp để gửi Tiến (PM).
- **Đã thực hiện:**
  - Tạo `src/models/CongNoItem.java` (DTO công nợ 8 thuộc tính đúng Mục 5.2 tài liệu 3.2).
  - Tạo `src/services/KhoanThuService.java` hoàn chỉnh UC08–UC10: CRUD khoản thu bắt buộc/đợt tự nguyện (tự sinh mã, kiểm tra trùng, `BigDecimal`), `updateDonGia` không ảnh hưởng snapshot, `lapKyThu` sinh phiếu thu cho hộ `DANG_O` × khoản `BAT_BUOC` trong Transaction + Audit Log, `getKyThuByMonth`, `tinhPhi` HALF_UP, `xuatThongBaoThu` ra `.xlsx` + Audit Log `EXPORT`.
  - Tạo `src/services/ThuPhiService.java` hoàn chỉnh UC11–UC12: `getPhieuThuCanThu`, `getDotTuNguyenDangMo`, `getCongNo` (chỉ phiếu chưa hoàn thành, khoản bắt buộc, lọc kỳ/khoản/trạng thái, tính `soNgayQuaHan`), `recordPayment` (nộp một phần/nhiều lần, chặn vượt `getSoTienConThieu()`, tự nguyện `phieuThuId = NULL`, sinh mã biên lai `BL-yyyyMM-xxxx`), `cancelPayment` (chỉ `DA_HUY` + `ly_do_dieu_chinh`, tính lại phiếu thu, Audit Log `ACTION_CANCEL`; không có `suaKhoanNop`/`adjustPayment`), `xuatExcelCongNo`.
  - Tự kiểm thử với DB sạch: **26/26 PASS** (gồm kiểm tra số liệu seed 7.354.800 / 1.000.000 / 560.000); nạp lại `bluemoon_schema.sql` về seed gốc; chạy lại `CoreSmokeTest` **5/5 PASS**.
  - Ghi chú cho Tiến: các model Core chưa có helper methods như Mục 5.2 (isBatBuoc, getKyLabel, isDaNopDu, isHopLe...); chưa có Controller/FXML vì Tuấn chưa bàn giao; code chưa commit/push.
- **Tệp đã tạo/cập nhật:**
  - `src/models/CongNoItem.java`
  - `src/services/KhoanThuService.java`
  - `src/services/ThuPhiService.java`
  - `bao-cao/2026-12-18_1031_hoan-thanh-congnoitem-khoanthu-thuphi-service.md`
  - `bao-cao/README.md`
  - `NHAT_KY_SU_DUNG.md` (tệp này)
