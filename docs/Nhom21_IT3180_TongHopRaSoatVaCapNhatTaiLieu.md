# TỔNG HỢP RÀ SOÁT MÂU THUẪN, PHƯƠNG ÁN CHỐT & CẬP NHẬT TÀI LIỆU DỰ ÁN BLUEMOON (NHÓM 21)

- **Dự án:** Phần mềm quản lý và thu phí chung cư BlueMoon (v1.0) – Học phần IT3180 (Lớp 172881)
- **Ngày thực hiện rà soát & cập nhật:** 12/12/2026
- **Phạm vi đợt cập nhật này:** Đã xử lý và cập nhật đồng bộ **Nhóm 1 (Nghiệp vụ & CSDL – Mục 1 → 5)** và **Nhóm 2 (Phân quyền & Bảo mật – Mục 6 → 8)**. Các mục thuộc **Nhóm 3 & Nhóm 4** được ghi nhận ở phần cuối để nhóm thống nhất ở đợt tiếp theo.

---

## I. DANH SÁCH CÁC TÀI LIỆU ĐÃ ĐƯỢC CẬP NHẬT

1. `docs/CNPM Epic_User_story_Map.xlsx` (9 ô trong sheet `Epic-Focused User Story Map`)
2. `docs/CNPM User_story.xlsx` (16 ô trong sheet `User Story Acceptance Criteria`)
3. `docs/Nhom21_IT3180_TaiLieuDacTaYeuCau_SRS.docx` (Bảng Actors, Bảng IPO, Đặc tả UC01, UC02, UC04, UC05, UC06, UC08, UC09, UC10, UC11, UC13, UC15, Bảng NFR)
4. `docs/Nhom21_IT3180_ThietKeKienTruc_3.1.docx` (Mục 1.2, Mục 2.1–2.2, Data Dictionary Bảng `users`, `audit_log`, `ho_khau`, `khoan_thu`, `nop_tien`)
5. `docs/Phân-công-cv-p3.2.docx` (Mục 1 Chuẩn chung, Mục 2 Chữ ký hàm `PasswordUtil`, Mục 3.1–3.4 đầu việc của Bắc, Hải, Sơn, Tuấn)

### Quy ước & Giải thích các ký hiệu dùng trong báo cáo này

**1. Ký hiệu nghiệp vụ & tài liệu:**
| Ký hiệu | Ý nghĩa |
| :--- | :--- |
| **`E1` – `E8`** | Mã **Epic** (nhóm chức năng lớn): `E1` Tài khoản & truy cập; `E2` Hộ gia đình & nhân khẩu; `E3` Danh mục khoản thu; `E4` Ghi nhận & theo dõi thu phí; `E5` Tra cứu & thống kê; `E6`–`E7` Phí gửi xe & thu hộ điện/nước/internet (v2.0); `E8` Phân quyền & vận hành (Audit Log). |
| **`UC01` – `UC15`** | Mã **Use Case** (ca sử dụng) trong tài liệu đặc tả `SRS.docx`. |
| **`US-01` – `US-15`** | Mã **User Story** (câu chuyện người dùng) trong `CNPM User_story.xlsx` (ánh xạ 1–1 với `UC01`–`UC15`). |
| **`AC1` – `AC4`** | **Acceptance Criteria** – Tiêu chí chấp nhận số 1..4 (viết theo mẫu *Given – When – Then*) của mỗi User Story. |
| **`NFR-001` – `NFR-008`** | **Non-Functional Requirement** – Yêu cầu phi chức năng (bảo mật, phân quyền, hiệu năng, pháp lý, độ chính xác tiền tệ...). |
| **`IPO`** | Bảng phân tích **Input – Process – Output** (Đầu vào – Xử lý – Đầu ra) trong Chương 2 `SRS.docx`. |
| **`R1` / `R2`** | **Release 1** (11 US mức `Must` lõi của v1.0) / **Release 2** (4 US mức `Should`/`Could` bổ sung của v1.0). |
| **`RR-xx`** | Mã **Rủi ro** (Risk) trong file `Nhom21_IT3180_QuanLyRuiRo.xlsx` (VD: `RR-13`). |

**2. Ký hiệu tọa độ ô trong 2 file Excel (Chữ cái = Cột, Số = Dòng):**
- **Trong `CNPM Epic_User_story_Map.xlsx` (sheet `Epic-Focused User Story Map`):**
  - Cột **`D`** (`D5`, `D6`, `D7`): Cột **`USER ROLES`** (vai trò người dùng của từng Epic).
  - Cột **`G`** (`G4`, `G5`, `G6`, `G10`): Cột **`TASKS`** (công việc kỹ thuật & danh sách bảng CSDL của từng Epic).
  - Cột **`H`** (`H3`, `H10`): Cột **`ACCEPTANCE CRITERIA`** (tiêu chí chấp nhận cấp Epic).
  - *Số dòng tương ứng:* Dòng 3 = `E1`, Dòng 4 = `E2`, Dòng 5 = `E3`, Dòng 6 = `E4`, Dòng 7 = `E5`, Dòng 10 = `E8`.
- **Trong `CNPM User_story.xlsx` (sheet `User Story Acceptance Criteria`):**
  - Cột **`E`** (`E4`, `E13`, `E14`, `E31`, `E33`, `E42`, `E50`, `E67`, `E76`, `E85`, `E94`, `E97`, `E113`, `E130`, `E133`): Cột nội dung **`ACCEPTANCE CRITERIA`** (Given–When–Then) tại dòng tương ứng của từng User Story.
  - Cột **`J`** (`J4`): Cột **`DESCRIPTION`** (mô tả/ghi chú bổ sung cho User Story).

---

## II. CHI TIẾT CÁC VẤN ĐỀ, PHƯƠNG ÁN CHỐT & THAY ĐỔI ĐÃ THỰC HIỆN

### NHÓM 1: NGHIỆP VỤ & CƠ SỞ DỮ LIỆU

#### 1. Mô hình bảng `phieu_thu` (1 phiếu/hộ vs. 1 phiếu/hộ/khoản thu)
- **Vấn đề trước đó:**
  - `SRS.docx` (`UC10` bước 3) và `CNPM User_story.xlsx` (`US-10` AC1) mô tả: *"tạo 1 phiếu thu cho mỗi hộ đang ở, gồm từng khoản và tổng tiền = ∑(đơn giá × diện tích)"*.
  - Trong khi đó, `ThietKeKienTruc_3.1.docx` (Bảng 8 `phieu_thu`) và `Phân-công-cv-p3.2.docx` thiết kế ràng buộc `UNIQUE(ky_thu_id, ho_khau_id, khoan_thu_id)` — tức là **mỗi hộ × mỗi khoản thu bắt buộc là 1 bản ghi `phieu_thu` riêng**.
- **Phương án đã chốt:** Giữ nguyên thiết kế CSDL ở `3.1` để đảm bảo chuẩn 3NF và hỗ trợ thu/theo dõi công nợ theo từng khoản. Trên giao diện (`UC10`, `UC11`, `UC12`) hiển thị **gom theo hộ** kèm tổng tiền và chi tiết từng khoản.
- **Thay đổi đã thực hiện:**
  - `SRS.docx`: Cập nhật Bảng IPO (`E3`) và `UC10` bước 3–4 (sinh phiếu thu theo từng khoản thu bắt buộc cho mỗi hộ đang ở, ràng buộc không trùng bộ ba `(kỳ thu, hộ, khoản thu)`, hiển thị bảng tổng hợp gom theo hộ).
  - `CNPM User_story.xlsx`: Cập nhật `US-10` AC1 (`E85`).
  - `CNPM Epic_User_story_Map.xlsx`: Cập nhật `G5` (`E3`).
  - `Phân-công-cv-p3.2.docx`: Cập nhật đầu việc của Nguyễn Bá Bắc (Mục 3.1) và Mai Anh Tuấn (Mục 3.4d).

---

#### 2. Đồng bộ trường dữ liệu đầu vào giữa CSDL `3.1` và Đặc tả `SRS`
- **Vấn đề trước đó:**
  - `khoan_thu` (Bảng 6, `3.1`) bắt buộc cột `ma_khoan_thu VARCHAR(20) UNIQUE NOT NULL`, nhưng bảng đầu vào `UC08` & `UC09` trong `SRS` không nhắc đến trường này.
  - `nop_tien` (Bảng 9, `3.1`) có cột `hinh_thuc ENUM('TIEN_MAT', 'CHUYEN_KHOAN') NOT NULL`, nhưng bảng đầu vào `UC11` trong `SRS` thiếu trường này.
  - `ho_khau` (Bảng 3, `3.1`) có cột `ngay_lap DATE NOT NULL`, nhưng bảng đầu vào `UC04` trong `SRS` thiếu trường này.
  - `UC06` (`SRS`) chưa làm rõ luồng đăng ký **Tạm trú** cho người ngoài hộ (chưa có bản ghi trong `nhan_khau`).
- **Phương án đã chốt:**
  - **`ma_khoan_thu`:** Hệ thống **tự sinh mã duy nhất** (không bắt người dùng nhập tay trên form, hiển thị chỉ đọc sau khi tạo).
  - **`hinh_thuc` (`UC11`):** Bổ sung vào form/bảng input với mặc định `Tiền mặt`.
  - **`ngay_lap` (`UC04`):** Bổ sung vào form/bảng input với mặc định ngày hiện tại.
  - **Tạm trú (`UC06`):** Cho nhập đồng thời thông tin cá nhân (`nhan_khau`, trạng thái `TAM_TRU`) và thông tin biến động (`bien_dong_nhan_khau`) trong cùng biểu mẫu.
- **Thay đổi đã thực hiện:**
  - `SRS.docx`:
    - Bổ sung dòng `Ngày lập` vào bảng đầu vào `UC04` và bước 3 `UC04`.
    - Bổ sung dòng `Mã khoản thu` (*Hệ thống tự sinh*) vào bảng đầu vào `UC08`, cập nhật bước 5 `UC08` & bước 3, 5 `UC09` (thống nhất `Ngày hiệu lực (ngày bắt đầu)`).
    - Bổ sung dòng `Hình thức nộp` vào bảng đầu vào `UC11`, cập nhật bước 3 `UC11` và Bảng IPO (`E4`).
    - Làm rõ bước 3 và bước 5 của `UC06` cho 2 nhóm: nhân khẩu đã có trong hộ và đăng ký `Tạm trú` cho người ngoài hộ.
  - `CNPM User_story.xlsx`: Cập nhật `E31` (`US-04`), `E50` (`US-06`), `E67` (`US-08`), `E76` (`US-09`), `E94` (`US-11`).
  - `ThietKeKienTruc_3.1.docx`: Cập nhật mô tả cột `ma_khoan_thu` trong Bảng 6 `khoan_thu` và Mục 1.2, 2.1.
  - `Phân-công-cv-p3.2.docx`: Bổ sung yêu cầu tự sinh `ma_khoan_thu`, chọn hình thức nộp, và tạo nhân khẩu `TAM_TRU` đồng thời với biến động vào đầu việc của Bắc, Hải, Tuấn.

---

#### 3. Đồng bộ Chủ hộ giữa bảng `ho_khau` (`UC04`) và bảng `nhan_khau` (`UC05`)
- **Vấn đề trước đó:** Bảng `ho_khau` lưu `ten_chu_ho`, bảng `nhan_khau` cũng lưu `quan_he_chu_ho = 'Chủ hộ'` nhưng chưa quy định cơ chế đồng bộ giữa hai bảng khi thêm mới hoặc đổi chủ hộ.
- **Phương án đã chốt:**
  - Khi thêm hộ mới ở `UC04`: nhập `ten_chu_ho` ban đầu và nhắc bổ sung nhân khẩu `'Chủ hộ'` ở `UC05`.
  - Khi thêm/đổi nhân khẩu `'Chủ hộ'` tại `UC05`: `NhanKhauService` **tự động đồng bộ `ho_khau.ten_chu_ho`**.
  - Khi sửa hộ tại `UC04`: chỉ cho sửa tay `ten_chu_ho` nếu hộ chưa tạo nhân khẩu `'Chủ hộ'`; nếu đã có thì phải đổi qua chức năng Đổi chủ hộ ở `UC05`.
- **Thay đổi đã thực hiện:**
  - `SRS.docx`: Cập nhật `UC04` (bước 4, 5) và `UC05` (bước 5, 5a).
  - `CNPM User_story.xlsx`: Cập nhật `E31`, `E33` (`US-04`) và `E42` (`US-05`).
  - `ThietKeKienTruc_3.1.docx`: Cập nhật Mục 1.2, Mục 2.2 (quan hệ `ho_khau – nhan_khau`) và Bảng 3 (`ho_khau.ten_chu_ho`).
  - `Phân-công-cv-p3.2.docx`: Bổ sung vào Mục 1 (Toàn vẹn dữ liệu) và Mục 3.2 (Nguyễn Hoàng Hải).

---

#### 4. Quy tắc "Sửa" vs. "Hủy" giao dịch nộp tiền (`UC11` – bảng `nop_tien`)
- **Vấn đề trước đó:** Các tài liệu ghi chung *"sửa hoặc hủy phiếu nộp"* kèm `ly_do_dieu_chinh`, chưa rõ có cho sửa trực tiếp số tiền đã thu trên chứng từ cũ hay không (dễ làm sai lệch dấu vết kế toán và mã biên lai).
- **Phương án đã chốt (Phương án A – Chuẩn kế toán):** **Không cho sửa trực tiếp số tiền đã thu** trên phiếu nộp đã lưu. Khi ghi sai, chỉ cho phép **Hủy giao dịch (`trang_thai = 'DA_HUY'`) kèm bắt buộc nhập `ly_do_dieu_chinh`**, hệ thống tự động trừ lại `so_tien_da_nop` và cập nhật lại `trang_thai` của `phieu_thu`, ghi Audit Log; sau đó lập giao dịch nộp mới nếu cần thu lại.
- **Thay đổi đã thực hiện:**
  - `SRS.docx`: Cập nhật Mục 1.2 (`E4`), Bảng IPO (`E4`), Mô tả và luồng 5a của `UC11`.
  - `CNPM User_story.xlsx`: Cập nhật `E97` (`US-11` AC4).
  - `CNPM Epic_User_story_Map.xlsx`: Cập nhật `G6` (`E4`).
  - `ThietKeKienTruc_3.1.docx`: Cập nhật Mục 1.2, Mục 2.1, Bảng 2 (`audit_log.ly_do`) và Bảng 9 (`nop_tien` – mô tả, cột `trang_thai`, `ly_do_dieu_chinh`).
  - `Phân-công-cv-p3.2.docx`: Cập nhật Mục 1 (Toàn vẹn dữ liệu), Mục 3.1 (Bắc) và Mục 3.4e (Tuấn).

---

#### 5. Đồng bộ tên 9 bảng MySQL trong `Epic Map`
- **Vấn đề trước đó:** `CNPM Epic_User_story_Map.xlsx` (cột `TASKS`) vẫn dùng 10 tên bảng tiếng Anh cũ (`household`, `resident`, `residency_event`, `fee_type`, `fee_period`, `invoice`, `payment`, `receipt`, `role`, `audit_log`), lệch với 9 bảng tiếng Việt đã chốt ở `3.1` & `3.2`.
- **Phương án đã chốt:** Dùng thống nhất 9 bảng tiếng Việt chuẩn 3NF của `3.1`: `users`, `audit_log`, `ho_khau`, `nhan_khau`, `bien_dong_nhan_khau`, `khoan_thu`, `ky_thu`, `phieu_thu`, `nop_tien` (gộp `role` vào bảng `users`).
- **Thay đổi đã thực hiện:**
  - `CNPM Epic_User_story_Map.xlsx`: Cập nhật `G4` (`E2`), `G5` (`E3`), `G6` (`E4`), `G10` (`E8`).

---

### NHÓM 2: PHÂN QUYỀN (RBAC) & BẢO MẬT

#### 6. Cơ chế Đăng ký tài khoản (`UC01`) & Tài khoản khởi tạo `TRUONG_BQT`
- **Vấn đề trước đó:** Đề bài gốc vừa có luồng *"Đăng kí tài khoản"* vừa yêu cầu *"đăng nhập với tài khoản đã cung cấp"*; `US-01` để câu hỏi mở *"tự đăng ký hay Trưởng BQT cấp/duyệt?"*; `SRS` cho tự đăng ký thành `THANH_VIEN_BQT` ở trạng thái `HOAT_DONG` ngay (tiềm ẩn rủi ro bảo mật dữ liệu cư dân `NFR-006`) và chưa nêu cách tạo tài khoản `TRUONG_BQT` đầu tiên.
- **Phương án đã chốt (Phương án B – Chờ duyệt):**
  - Script khởi tạo CSDL bắt buộc **seed sẵn tối thiểu 1 tài khoản `TRUONG_BQT`** ở trạng thái `HOAT_DONG`.
  - Người dùng tự đăng ký qua `UC01` được tạo với vai trò mặc định `THANH_VIEN_BQT` và trạng thái **`CHO_DUYET`** (chưa được đăng nhập ngay).
  - Tại `UC02`: chỉ tài khoản `HOAT_DONG` mới được đăng nhập. Nếu sai tên đăng nhập hoặc sai mật khẩu, báo lỗi chung theo `NFR-002`; chỉ khi đúng mật khẩu nhưng tài khoản đang `CHO_DUYET` hoặc `BI_KHOA` mới thông báo trạng thái tài khoản tương ứng.
  - Tại `UC15a`: `TRUONG_BQT` thực hiện duyệt kích hoạt (`CHO_DUYET → HOAT_DONG`), khóa/mở khóa (`BI_KHOA ↔ HOAT_DONG`) và gán/đổi vai trò.
- **Thay đổi đã thực hiện:**
  - `SRS.docx`: Cập nhật Bảng IPO (`E1`), `UC01` (bước 5, hậu điều kiện), `UC02` (tiền điều kiện, bước 3, bổ sung luồng thay thế `3b` và đổi `3b` cũ thành `3c`), `UC15` (mô tả, bước 2, 3) và `NFR-003`.
  - `CNPM User_story.xlsx`: Cập nhật `E4`, `J4` (`US-01`), `E13`, `E14` (`US-02`), `E133` (`US-15`).
  - `CNPM Epic_User_story_Map.xlsx`: Cập nhật `H3` (`E1`), `G10`, `H10` (`E8`).
  - `ThietKeKienTruc_3.1.docx`: Cập nhật Bảng 1 `users` (đổi `trang_thai` sang `ENUM('CHO_DUYET', 'HOAT_DONG', 'BI_KHOA') DEFAULT 'CHO_DUYET'`, ghi chú seed sẵn `TRUONG_BQT`).
  - `Phân-công-cv-p3.2.docx`: Cập nhật Mục 1 (Bảo mật & Phân quyền), Mục 3.3 (Sơn) và Mục 3.4g (Tuấn).

---

#### 7. Chuẩn hóa Ma trận phân quyền 3 vai trò (`TRUONG_BQT`, `THANH_VIEN_BQT`, `THU_QUY`)
- **Vấn đề trước đó:**
  - `Epic Map` (`E3`) liệt kê cả `Thủ quỹ` trong quản lý danh mục khoản thu (`UC08`–`UC10`), và `E4` liệt kê cả `Thành viên BQT` trong khi `SRS` không cho `Thành viên BQT` dùng `UC11`.
  - `Epic Map` (`E5`) thiếu `Thủ quỹ` trong khi `SRS` cho `Thủ quỹ` dùng `UC13`, `UC14`.
  - Chưa làm rõ việc `Thủ quỹ` khi dùng `UC13` (Tra cứu) có được xem thông tin nhân khẩu nhạy cảm (`CCCD`, `ngày sinh`) hay không.
- **Phương án đã chốt:** Chuẩn hóa thống nhất theo 3 vai trò:
  - **`THANH_VIEN_BQT`:** `UC02`, `UC03`, `UC04`–`UC07`, `UC08`–`UC10`, `UC12`, `UC13`–`UC14` *(không có `UC11` và `UC15`)*.
  - **`THU_QUY` (Kế toán):** `UC02`, `UC03`, `UC11`, `UC12`, `UC13`–`UC14` *(không có `UC04`–`UC10` và `UC15`; riêng tại `UC13` chỉ tra cứu Hộ gia đình & Phiếu thu, **ẩn/chặn tab Nhân khẩu chi tiết** theo `NFR-006`)*.
  - **`TRUONG_BQT`:** Toàn quyền `UC02`–`UC15`.
- **Thay đổi đã thực hiện:**
  - `CNPM Epic_User_story_Map.xlsx`: Cập nhật cột `USER ROLES` tại `D5` (`E3`), `D6` (`E4`) và `D7` (`E5`).
  - `CNPM User_story.xlsx`: Cập nhật `E113` (`US-13`) và `E130` (`US-15`).
  - `SRS.docx`: Cập nhật Bảng Actors (Mục 2.1), `UC11`, `UC13` (bước 1 + bổ sung luồng thay thế `1a`) và `NFR-003`.
  - `Phân-công-cv-p3.2.docx`: Cập nhật Mục 1, Mục 3.3 (Sơn) và Mục 3.4f (Tuấn).

---

#### 8. Chốt 1 thuật toán băm mật khẩu duy nhất
- **Vấn đề trước đó:** Các tài liệu ghi song song `"BCrypt/SHA-256"`, chưa chốt dùng thuật toán nào.
- **Phương án đã chốt (Phương án A):** Chốt duy nhất thuật toán **BCrypt** (tự động kèm salt, sử dụng thư viện `jBCrypt` trong `PasswordUtil`).
- **Thay đổi đã thực hiện:**
  - Loại bỏ toàn bộ cụm `SHA-256` / `BCrypt/SHA-256` và chuẩn hóa sang **BCrypt** trên `SRS.docx` (`UC01`, `UC02`, `NFR-002`, IPO), `ThietKeKienTruc_3.1.docx` (Mục 1.2, Bảng 1 `users`), `Phân-công-cv-p3.2.docx` (Mục 1, Bảng chữ ký hàm `PasswordUtil`, Mục 3.3), `CNPM Epic_User_story_Map.xlsx` (`H3`) và `CNPM User_story.xlsx` (`E4`).

---

## III. CÁC VẤN ĐỀ TỒN ĐỌNG CHƯA XỬ LÝ (GHI NHẬN CHO ĐỢT TIẾP THEO)

Các nội dung thuộc **Nhóm 3** và **Nhóm 4** dưới đây chưa được chỉnh sửa trong đợt này và cần nhóm thống nhất tiếp:

1. **Màn hình Dashboard (`Phân-công-cv-p3.2.docx` vs. `SRS`):** Chưa có mô tả chi tiết các thẻ KPI / biểu đồ hiển thị trên Trang chủ Dashboard theo từng vai trò.
2. **Định dạng xuất/in Thông báo thu (`UC10`) & Biên lai (`UC11`):** `ExcelExporter` mới chỉ nêu phục vụ `UC07`, `UC12`, `UC14`; cần chốt `UC10` và `UC11` xuất `.xlsx`, `.pdf`, hay xem trước/in qua JavaFX `PrinterJob`.
3. **Kích thước cửa sổ màn hình chính:** Cần thống nhất cách xử lý hiển thị khi demo giữa chuẩn thiết kế Figma `1440×1024` và độ phân giải laptop phổ biến (`1280×720` / `1366×768` nêu tại `RR-13`).
4. **Cấu trúc mã nguồn & tiến độ thực tế:**
   - Bổ sung thư mục `src/utils` trên repo GitHub để khớp 6 package của `3.1`.
   - Chốt thứ tự triển khai Pha 4 (ưu tiên hoàn thành 11/11 US mức `Must` thuộc R1 trước rồi tới 4 US thuộc R2) và bộ dữ liệu mẫu thống nhất (số căn hộ mẫu, đơn giá phí dịch vụ/quản lý, tài khoản seed sẵn).

---

## IV. LƯU Ý PHỐI HỢP NHANH CHO CÁC THÀNH VIÊN

- **Lê Trần Mạnh Tiến (PM / 3.1):** Bổ sung seed tối thiểu 1 tài khoản `TRUONG_BQT` (`HOAT_DONG`), cột `trang_thai` có `'CHO_DUYET'` vào script SQL khởi tạo, và tạo thư mục `src/utils`.
- **Nguyễn Bá Bắc (E3, E4):** Bổ sung logic tự sinh `ma_khoan_thu`, chọn `hinh_thuc` nộp tiền, và xử lý `UC11` chỉ hủy (`DA_HUY`) kèm `ly_do_dieu_chinh` (không sửa trực tiếp số tiền).
- **Nguyễn Hoàng Hải (E2):** Bổ sung đồng bộ `ho_khau.ten_chu_ho` từ `NhanKhauService` khi thêm/đổi chủ hộ, và luồng nhập thông tin cá nhân + biến động cùng lúc cho trường hợp `TAM_TRU` ở `UC06`.
- **Nguyễn Hoàng Thái Sơn (E1, E5, E8 & Đặc tả UI):** Cập nhật Sequence/Class cho luồng `CHO_DUYET` (`UC01` → `UC02` → `UC15a`), dùng `BCrypt` trong `PasswordUtil`, và ẩn tra cứu nhân khẩu chi tiết với `THU_QUY` tại `UC13`.
- **Mai Anh Tuấn (UI/UX – Figma):** Thiết kế đồng bộ: mã khoản thu chỉ đọc/tự sinh ở `UC08`–`UC09`, bảng kỳ thu gom theo hộ ở `UC10`, thêm chọn `Hình thức nộp` & nút `Hủy giao dịch` (kèm popup lý do, không có nút sửa tiền) ở `UC11`, ẩn tab Nhân khẩu ở `UC13` cho Thủ quỹ, và thêm nút/trạng thái Duyệt tài khoản `CHO_DUYET` ở `UC15a`.
