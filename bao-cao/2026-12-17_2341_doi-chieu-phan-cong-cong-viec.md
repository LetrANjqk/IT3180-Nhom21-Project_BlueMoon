# Báo cáo: Đối chiếu file phân công công việc và thiết lập báo cáo riêng

- **Thời gian:** 2026-12-17 23:41
- **Yêu cầu:** Đọc luôn file phân công công việc; từ nay mỗi lần làm xong phải viết một bản báo cáo riêng ghi rõ đã làm/sửa những gì.

## Đã đọc
- `Phân-công-cv-p3.2.docx` (bản phân công Phần 3.2 cũ):
  - Bắc phụ trách phân hệ E3, E4 – UC08, UC09, UC10, UC11, UC12.
  - Sản phẩm: Package Diagram, 4 Sequence Diagram, Class Diagram chi tiết và Bảng đặc tả lớp; nộp file Word + ảnh PNG nền trắng độ phân giải cao + file nguồn sơ đồ.
  - Yêu cầu nội dung: bảng chữ ký hàm dùng chung, tên gói/lớp/bảng đúng chuẩn, tính phí BigDecimal làm tròn đến đồng, snapshot đơn giá/diện tích, UNIQUE phiếu thu, không nộp vượt, hỗ trợ nộp một phần, bắt buộc lý do khi hủy.
- `Phân-Công-cv-Pha4.docx` (bản phân công Pha 4 mới):
  - Bắc là Backend Dev (E3, E4) & Kế hoạch; Release 1 gồm UC08–UC11, Release 2 gồm UC12.
  - Nhánh Git: `feature/e3-khoanthu-kythu`, `feature/e4-thuphi`, `feature/e4-congno`.
  - Nhiệm vụ trọng tâm: đồng bộ DTO `CongNoItem` trong `models`; nắm hợp đồng Core (`ExcelExporter` gọi tĩnh, `PhieuThu.getSoTienConThieu()`, `AuditLogService.ACTION_CANCEL`); triển khai `KhoanThuService`/`ThuPhiService`; lập kỳ thu lưu snapshot; xuất `.xlsx` bằng Apache POI + in bằng JavaFX `PrinterJob`; UC11 chỉ hủy `cancelPayment()` → `DA_HUY` + Audit Log `CANCEL`, không viết `suaKhoanNop()`/`adjustPayment()`; UC12 lọc công nợ chỉ cộng giao dịch `HOP_LE` và loại trừ phiếu `DA_HUY`.
  - Phụ lục cũng ghi các việc đồng bộ Word 3.2 và xuất đủ 6 ảnh PNG từ 6 tệp `.drawio` (khớp các nội dung đã thực hiện ở các báo cáo trước).

## Kết quả đối chiếu
- Tài liệu `docs/diagrams/3.2_NguyenBaBac.docx` hiện đã khớp các yêu cầu phân công và quy tắc đã chốt:
  - Đủ 6 sơ đồ (1 Package, 4 Sequence, 1 Class), 6 ảnh PNG và 6 tệp `.drawio`; đường dẫn đã ở `docs/diagrams/`.
  - Đã bỏ `suaKhoanNop()`/`adjustPayment()`, dùng `cancelPayment()` + `DA_HUY` + `AuditLogService.ACTION_CANCEL` (không dùng `DELETE`).
  - Gói phẳng `controllers`, DTO `CongNoItem` trong `models`, `ExcelExporter.exportTable(...)` tĩnh, `PhieuThu.getSoTienConThieu()`, đợt tự nguyện `soTienNop > 0`, có overload `log(Connection conn, ...)` và ghi rõ quyền `TRUONG_BQT` cho `getLogs()`.
  - Có quy tắc xuất `.xlsx` UTF-8 bằng Apache POI và in trực tiếp bằng JavaFX `PrinterJob` (không dùng PDF).
- Trong lượt này không phát sinh chỉnh sửa mới trên file Word/biểu đồ (không có sai lệch mới cần sửa).

## Đã tạo / cập nhật
- Tạo thư mục `bao-cao/` và tệp hướng dẫn `bao-cao/README.md`.
- Tạo 3 báo cáo riêng:
  - `bao-cao/2026-12-17_2315_sua-tai-lieu-3.2-theo-gop-y.md`
  - `bao-cao/2026-12-17_2334_doi-chieu-chot-quy-tac-va-cap-nhat-word.md`
  - `bao-cao/2026-12-17_2341_doi-chieu-phan-cong-cong-viec.md` (báo cáo này)
- Cập nhật `NHAT_KY_SU_DUNG.md` với mục nhật ký cho lần sử dụng này.

## Việc cần lưu ý cho các bước tiếp theo
- Từ nay sau mỗi đầu việc sẽ tạo thêm một tệp báo cáo mới trong `bao-cao/`.
- Việc tải 6 ảnh PNG lên Google Drive vẫn cần thao tác thủ công ngoài kho Git.
- Khi bắt đầu code Pha 4 cho Bắc, thực hiện đúng theo `Phân-Công-cv-Pha4.docx` và `Chốt_Quy_Tắc_Pha4.docx` (đặc biệt quy tắc UC11, UC12 và hợp đồng Core).
