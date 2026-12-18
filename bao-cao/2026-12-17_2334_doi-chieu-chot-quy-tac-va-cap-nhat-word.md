# Báo cáo: Đối chiếu Chốt_Quy_Tắc_Pha4.docx và cập nhật Word

- **Thời gian:** 2026-12-17 23:34
- **Yêu cầu:** Đọc phần chốt quy tắc trong `Chốt_Quy_Tắc_Pha4.docx` và cập nhật tài liệu Word Phần 3.2 cho khớp.

## Đã đọc
- `Chốt_Quy_Tắc_Pha4.docx`: quy tắc UC11 & Audit Log, cấu trúc gói phẳng `controllers`, hợp đồng Core Scaffolding & DTO, ràng buộc nghiệp vụ/kỹ thuật (đợt tự nguyện `soTienNop > 0`, xuất `.xlsx` bằng Apache POI, in bằng JavaFX `PrinterJob` không dùng PDF, v.v.).

## Đã sửa
### 1. UC11 & Audit Log
- Bổ sung ghi rõ hủy giao dịch dùng hằng số `AuditLogService.ACTION_CANCEL` (giá trị `"CANCEL"`, không dùng `"DELETE"`).
- Cập nhật luồng `cancelPayment()`: chuyển `DA_HUY`, bắt buộc `ly_do_dieu_chinh`, tính lại `phieu_thu` trong cùng Transaction, sau đó ghi nhận giao dịch mới nếu cần (Mục 3.3, bảng thông điệp UC11, bảng phương thức Controller/Service, bảng đối chiếu).

### 2. AuditLogService (Mục 1.3 & 5.5)
- Bổ sung overload `log(Connection conn, userId: int, ...)` khai báo `throws SQLException` dùng cho thao tác nhiều bảng trong cùng Transaction.
- Ghi rõ `log(int userId, ...)` dùng cho thao tác đơn lẻ; `getLogs(...)` chỉ dành cho vai trò `TRUONG_BQT` (Controller kiểm tra qua `SessionManager.hasRole("TRUONG_BQT")`).
- Cập nhật mô tả ngoại lệ tại Mục 5.1 cho đúng hai overload.

### 3. Xuất tệp & in ấn
- Bổ sung quy tắc: xuất tệp `.xlsx` chuẩn UTF-8 bằng Apache POI qua `ExcelExporter`; in trực tiếp bằng JavaFX `PrinterJob`, không dùng thư viện PDF.
- Cập nhật vào Mục 1.2, 3.2 (UC10), Mục 5.5 (`ExcelExporter`) và bảng đối chiếu (Mục 6).

### 4. DTO & biểu đồ lớp
- Ghi rõ `CongNoItem` là DTO phụ trợ đặt thống nhất trong gói `models`.
- Bổ sung overload `log(conn, ...)` vào biểu đồ lớp `class_diagram.drawio`, xuất lại `3.6_class_diagram.png` và cập nhật ảnh nhúng trong file Word.

## Tệp đã cập nhật
- `docs/diagrams/3.2_NguyenBaBac.docx`
- `docs/diagrams/source_drawio/class_diagram.drawio`
- `docs/diagrams/png/3.6_class_diagram.png`
- `NHAT_KY_SU_DUNG.md` (bổ sung mục nhật ký mới)

## Ghi chú
- Các nội dung đã sửa trước đó (gói phẳng `controllers`, DTO trong `models`, `ExcelExporter.exportTable` tĩnh, `PhieuThu.getSoTienConThieu()`, đợt tự nguyện `> 0`) được kiểm tra lại và vẫn khớp `Chốt_Quy_Tắc_Pha4.docx`.
- Phần tải ảnh lên Google Drive vẫn là thao tác thủ công.
