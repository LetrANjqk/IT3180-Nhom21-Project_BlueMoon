-- ============================================================================
-- HỆ THỐNG QUẢN LÝ VÀ THU PHÍ CHUNG CƯ BLUEMOON (v1.0)
-- Học phần: IT3180 - Nhập môn Công nghệ phần mềm (Mã lớp: 172881) - Nhóm 21
-- Tệp: database/bluemoon_schema.sql
-- Mô tả: Khởi tạo CSDL bluemoon_db gồm 9 bảng chuẩn 3NF (theo Thiết kế 3.1 v2
--        và bản đồng bộ PR #17), đầy đủ khóa ngoại, ràng buộc CHECK/UNIQUE,
--        chỉ mục tối ưu truy vấn (NFR-005) và dữ liệu mẫu phục vụ phát triển/demo.
-- Hệ quản trị yêu cầu: MySQL 8.0+ (UTF-8 / utf8mb4_unicode_ci)
--
-- TÀI KHOẢN SEED MẪU (Mật khẩu đã băm bằng BCrypt $2a$10$ tương thích jBCrypt):
--   1. admin_bqt   / Admin@123   | Role: TRUONG_BQT     | Trạng thái: HOAT_DONG
--   2. bqt_member  / Bqt@12345   | Role: THANH_VIEN_BQT | Trạng thái: HOAT_DONG
--   3. thu_quy     / ThuQuy@123  | Role: THU_QUY        | Trạng thái: HOAT_DONG
--   4. bqt_pending / Pending@123 | Role: THANH_VIEN_BQT | Trạng thái: CHO_DUYET
-- ============================================================================

CREATE DATABASE IF NOT EXISTS bluemoon_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE bluemoon_db;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- Xóa bảng cũ theo thứ tự ngược khóa ngoại để script có thể chạy lại sạch (idempotent)
DROP TABLE IF EXISTS nop_tien;
DROP TABLE IF EXISTS phieu_thu;
DROP TABLE IF EXISTS ky_thu;
DROP TABLE IF EXISTS khoan_thu;
DROP TABLE IF EXISTS bien_dong_nhan_khau;
DROP TABLE IF EXISTS nhan_khau;
DROP TABLE IF EXISTS ho_khau;
DROP TABLE IF EXISTS audit_log;
DROP TABLE IF EXISTS users;

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- PHẦN 1: KHỞI TẠO 9 BẢNG CHUẨN 3NF
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Bảng 1: users (Quản lý tài khoản và phân quyền - UC01, UC02, UC03, UC15)
-- ----------------------------------------------------------------------------
CREATE TABLE users (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(255) NOT NULL COMMENT 'Mật khẩu băm bằng BCrypt (NFR-002)',
    ho_ten        VARCHAR(100) NOT NULL,
    so_dien_thoai VARCHAR(15)  NULL,
    email         VARCHAR(100) NULL,
    chuc_vu       VARCHAR(100) NULL,
    role          ENUM('TRUONG_BQT', 'THANH_VIEN_BQT', 'THU_QUY')
                               NOT NULL DEFAULT 'THANH_VIEN_BQT',
    trang_thai    ENUM('CHO_DUYET', 'HOAT_DONG', 'BI_KHOA')
                               NOT NULL DEFAULT 'CHO_DUYET',
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_username UNIQUE (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Bảng 2: audit_log (Nhật ký thao tác hệ thống - UC15b, NFR-003, chỉ đọc trên UI)
-- ----------------------------------------------------------------------------
CREATE TABLE audit_log (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id       INT          NOT NULL,
    hanh_dong     VARCHAR(50)  NOT NULL COMMENT 'CREATE, UPDATE, DELETE, CANCEL, EXPORT, ROLE_CHANGE',
    doi_tuong     VARCHAR(50)  NOT NULL COMMENT 'Tên bảng/đối tượng bị tác động',
    doi_tuong_id  INT          NULL,
    gia_tri_truoc TEXT         NULL     COMMENT 'Dữ liệu trước thay đổi (JSON)',
    gia_tri_sau   TEXT         NULL     COMMENT 'Dữ liệu sau thay đổi (JSON)',
    ly_do         TEXT         NULL     COMMENT 'Lý do điều chỉnh/hủy (bắt buộc khi hủy phiếu nộp)',
    thoi_gian     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Bảng 3: ho_khau (Quản lý hộ gia đình / căn hộ - UC04, UC10)
-- Lưu ý: Không đặt UNIQUE cứng toàn bảng trên ma_can_ho để cho phép thêm hộ mới
--        vào căn hộ cũ đã chuyển trạng thái 'NGUNG_SU_DUNG'.
--        Kiểm tra duy nhất ma_can_ho với trang_thai = 'DANG_O' tại HoKhauService.
-- ----------------------------------------------------------------------------
CREATE TABLE ho_khau (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    ma_can_ho     VARCHAR(20)   NOT NULL,
    ten_chu_ho    VARCHAR(100)  NOT NULL COMMENT 'Tự đồng bộ từ nhan_khau khi thêm/đổi/sửa Chủ hộ',
    dien_tich     DECIMAL(10,2) NOT NULL,
    so_dien_thoai VARCHAR(15)   NULL,
    ngay_lap      DATE          NOT NULL,
    trang_thai    ENUM('DANG_O', 'NGUNG_SU_DUNG')
                                NOT NULL DEFAULT 'DANG_O',
    updated_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_hokhau_dientich CHECK (dien_tich > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Bảng 4: nhan_khau (Quản lý nhân khẩu trong hộ - UC05, UC07, NFR-006)
-- ----------------------------------------------------------------------------
CREATE TABLE nhan_khau (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    ho_khau_id     INT          NOT NULL,
    ho_ten         VARCHAR(100) NOT NULL,
    ngay_sinh      DATE         NOT NULL,
    gioi_tinh      ENUM('NAM', 'NU') NOT NULL,
    cccd           VARCHAR(12)  NULL COMMENT '12 chữ số, NULL với trẻ nhỏ; cập nhật bản ghi cũ nếu quay lại/chuyển hộ',
    quan_he_chu_ho VARCHAR(50)  NOT NULL,
    nghe_nghiep    VARCHAR(100) NULL,
    trang_thai     ENUM('THUONG_TRU', 'TAM_TRU', 'TAM_VANG', 'KHONG_CON_CU_TRU')
                                NOT NULL DEFAULT 'THUONG_TRU',
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY idx_nhankhau_cccd (cccd),
    CONSTRAINT fk_nhankhau_hokhau
        FOREIGN KEY (ho_khau_id) REFERENCES ho_khau(id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Bảng 5: bien_dong_nhan_khau (Biến động cư trú, tạm trú, tạm vắng - UC06, UC07)
-- ----------------------------------------------------------------------------
CREATE TABLE bien_dong_nhan_khau (
    id                INT AUTO_INCREMENT PRIMARY KEY,
    nhan_khau_id      INT          NOT NULL,
    ho_khau_id        INT          NOT NULL,
    loai_bien_dong    ENUM('SINH_MOI', 'CHUYEN_DEN', 'CHUYEN_DI', 'QUA_DOI', 'TAM_TRU', 'TAM_VANG')
                                   NOT NULL,
    tu_ngay           DATE         NOT NULL,
    den_ngay          DATE         NULL,
    noi_den_di        VARCHAR(200) NULL,
    ly_do             TEXT         NULL,
    nguoi_ghi_nhan_id INT          NOT NULL,
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_biendong_ngay CHECK (den_ngay IS NULL OR den_ngay >= tu_ngay),
    CONSTRAINT fk_biendong_nhankhau
        FOREIGN KEY (nhan_khau_id) REFERENCES nhan_khau(id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_biendong_hokhau
        FOREIGN KEY (ho_khau_id) REFERENCES ho_khau(id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_biendong_user
        FOREIGN KEY (nguoi_ghi_nhan_id) REFERENCES users(id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Bảng 6: khoan_thu (Danh mục khoản thu bắt buộc & tự nguyện - UC08, UC09)
-- ----------------------------------------------------------------------------
CREATE TABLE khoan_thu (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    ma_khoan_thu   VARCHAR(20)   NOT NULL COMMENT 'Hệ thống tự sinh mã duy nhất',
    ten_khoan_thu  VARCHAR(100)  NOT NULL,
    loai_khoan_thu ENUM('BAT_BUOC', 'TU_NGUYEN') NOT NULL,
    don_gia        DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    ngay_hieu_luc  DATE          NOT NULL,
    ngay_ket_thuc  DATE          NULL,
    trang_thai     ENUM('DANG_AP_DUNG', 'NGUNG_AP_DUNG')
                                 NOT NULL DEFAULT 'DANG_AP_DUNG',
    mo_ta          TEXT          NULL,
    created_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_khoanthu_ma   UNIQUE (ma_khoan_thu),
    CONSTRAINT uq_khoanthu_ten  UNIQUE (ten_khoan_thu),
    CONSTRAINT chk_khoanthu_dongia CHECK (don_gia >= 0),
    CONSTRAINT chk_khoanthu_ngay   CHECK (ngay_ket_thuc IS NULL OR ngay_ket_thuc >= ngay_hieu_luc)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Bảng 7: ky_thu (Kỳ thu phí hàng tháng - UC10)
-- ----------------------------------------------------------------------------
CREATE TABLE ky_thu (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    thang        INT  NOT NULL,
    nam          INT  NOT NULL,
    han_nop      DATE NOT NULL,
    ngay_lap     DATE NOT NULL,
    nguoi_lap_id INT  NOT NULL,
    ghi_chu      TEXT NULL,
    CONSTRAINT uq_kythu_thang_nam UNIQUE (thang, nam),
    CONSTRAINT chk_kythu_thang    CHECK (thang BETWEEN 1 AND 12),
    CONSTRAINT chk_kythu_nam      CHECK (nam >= 2000),
    CONSTRAINT fk_kythu_user
        FOREIGN KEY (nguoi_lap_id) REFERENCES users(id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Bảng 8: phieu_thu (Nghĩa vụ phí bắt buộc của từng hộ theo kỳ - UC10, UC11, UC12)
-- ----------------------------------------------------------------------------
CREATE TABLE phieu_thu (
    id                INT AUTO_INCREMENT PRIMARY KEY,
    ky_thu_id         INT           NOT NULL,
    ho_khau_id        INT           NOT NULL,
    khoan_thu_id      INT           NOT NULL,
    don_gia_ap_dung   DECIMAL(15,2) NOT NULL COMMENT 'Snapshot đơn giá/m² tại thời điểm lập kỳ',
    dien_tich_ap_dung DECIMAL(10,2) NOT NULL COMMENT 'Snapshot diện tích hộ tại thời điểm lập kỳ',
    so_tien_phai_nop  DECIMAL(15,2) NOT NULL COMMENT 'ROUND(don_gia_ap_dung * dien_tich_ap_dung, 0)',
    so_tien_da_nop    DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    trang_thai        ENUM('CHUA_NOP', 'NOP_MOT_PHAN', 'DA_NOP')
                                    NOT NULL DEFAULT 'CHUA_NOP',
    CONSTRAINT uq_phieuthu_ky_ho_khoan UNIQUE (ky_thu_id, ho_khau_id, khoan_thu_id),
    CONSTRAINT chk_phieuthu_dongia     CHECK (don_gia_ap_dung >= 0),
    CONSTRAINT chk_phieuthu_dientich   CHECK (dien_tich_ap_dung > 0),
    CONSTRAINT chk_phieuthu_phainop    CHECK (so_tien_phai_nop >= 0),
    CONSTRAINT chk_phieuthu_danop      CHECK (so_tien_da_nop >= 0),
    CONSTRAINT fk_phieuthu_kythu
        FOREIGN KEY (ky_thu_id) REFERENCES ky_thu(id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_phieuthu_hokhau
        FOREIGN KEY (ho_khau_id) REFERENCES ho_khau(id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_phieuthu_khoanthu
        FOREIGN KEY (khoan_thu_id) REFERENCES khoan_thu(id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Bảng 9: nop_tien (Giao dịch nộp tiền và biên lai - UC11, UC14)
-- Lưu ý: Không sửa trực tiếp số tiền đã thu. Khi ghi sai chỉ Hủy (DA_HUY)
--        kèm ly_do_dieu_chinh. Thống kê UC14 bắt buộc lọc trang_thai = 'HOP_LE'.
-- ----------------------------------------------------------------------------
CREATE TABLE nop_tien (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    ma_bien_lai      VARCHAR(30)   NOT NULL,
    phieu_thu_id     INT           NULL     COMMENT 'NULL nếu là khoản đóng góp tự nguyện',
    ho_khau_id       INT           NOT NULL,
    khoan_thu_id     INT           NOT NULL,
    nguoi_nop        VARCHAR(100)  NOT NULL,
    so_tien_nop      DECIMAL(15,2) NOT NULL,
    ngay_nop         DATE          NOT NULL,
    hinh_thuc        ENUM('TIEN_MAT', 'CHUYEN_KHOAN')
                                   NOT NULL DEFAULT 'TIEN_MAT',
    nguoi_thu_id     INT           NOT NULL,
    trang_thai       ENUM('HOP_LE', 'DA_HUY')
                                   NOT NULL DEFAULT 'HOP_LE',
    ly_do_dieu_chinh TEXT          NULL     COMMENT 'Bắt buộc nhập khi hủy giao dịch ghi sai',
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_noptien_bienlai UNIQUE (ma_bien_lai),
    CONSTRAINT chk_noptien_sotien CHECK (so_tien_nop >= 0),
    CONSTRAINT fk_noptien_phieuthu
        FOREIGN KEY (phieu_thu_id) REFERENCES phieu_thu(id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_noptien_hokhau
        FOREIGN KEY (ho_khau_id) REFERENCES ho_khau(id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_noptien_khoanthu
        FOREIGN KEY (khoan_thu_id) REFERENCES khoan_thu(id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_noptien_user
        FOREIGN KEY (nguoi_thu_id) REFERENCES users(id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- PHẦN 2: CHỈ MỤC TỐI ƯU TRUY VẤN (INDEXING - ĐÁP ỨNG NFR-005 ≤ 2 GIÂY)
-- ============================================================================
CREATE INDEX idx_hokhau_ma              ON ho_khau (ma_can_ho);
CREATE INDEX idx_hokhau_chuho           ON ho_khau (ten_chu_ho);
CREATE INDEX idx_nhankhau_hoten         ON nhan_khau (ho_ten);
CREATE INDEX idx_nhankhau_hokhau        ON nhan_khau (ho_khau_id);
CREATE INDEX idx_biendong_ngay          ON bien_dong_nhan_khau (tu_ngay, den_ngay);
CREATE INDEX idx_phieuthu_ky_trangthai  ON phieu_thu (ky_thu_id, trang_thai);
CREATE INDEX idx_noptien_ngaynop        ON nop_tien (ngay_nop);
CREATE INDEX idx_noptien_trangthai      ON nop_tien (trang_thai);
CREATE INDEX idx_audit_thoigian         ON audit_log (thoi_gian);
-- Lưu ý: idx_nhankhau_cccd đã được tạo trực tiếp dưới dạng UNIQUE KEY trên bảng nhan_khau.

-- ============================================================================
-- PHẦN 3: DỮ LIỆU MẪU (SEED DATA)
-- ============================================================================

-- 3.1. Tài khoản mẫu (3 tài khoản HOAT_DONG theo 3 vai trò + 1 tài khoản CHO_DUYET)
INSERT INTO users (id, username, password_hash, ho_ten, so_dien_thoai, email, chuc_vu, role, trang_thai) VALUES
    (1, 'admin_bqt', '$2a$10$M7APODa.3gYWXVeXfqAjzOXl39DRX4ACgsQYE6mQtWVqkUtebiXqK', 'Lê Trần Mạnh Tiến', '0912000001', 'admin.bqt@bluemoon.vn', 'Trưởng Ban quản trị', 'TRUONG_BQT', 'HOAT_DONG'),
    (2, 'bqt_member', '$2a$10$b/6hn3gyAr80f86BnHB4CenVLwEXTgg2OJHuSxlKegubiLc.5pzV6', 'Nguyễn Hoàng Hải', '0912000002', 'bqt.member@bluemoon.vn', 'Thành viên Ban quản trị', 'THANH_VIEN_BQT', 'HOAT_DONG'),
    (3, 'thu_quy', '$2a$10$CmbuVbg5/Ld/2x4V7TjWy.v983ik6AOXAWrAYVYZ98YbnReDuK.T.', 'Nguyễn Bá Bắc', '0912000003', 'thuquy@bluemoon.vn', 'Thủ quỹ / Kế toán', 'THU_QUY', 'HOAT_DONG'),
    (4, 'bqt_pending', '$2a$10$A7ioc/dOna2zEPmYCALEmueibgxIjohQOov6FzFJ.N8l4Le4OlTqG', 'Nguyễn Hoàng Thái Sơn', '0912000004', 'pending.bqt@bluemoon.vn', 'Thành viên Ban quản trị', 'THANH_VIEN_BQT', 'CHO_DUYET');

-- 3.2. Hộ gia đình mẫu (11 hộ DANG_O + 1 hộ cũ P0602 NGUNG_SU_DUNG, diện tích 55–120 m²)
INSERT INTO ho_khau (id, ma_can_ho, ten_chu_ho, dien_tich, so_dien_thoai, ngay_lap, trang_thai) VALUES
    (1, 'P0601', 'Nguyễn Văn An', 65.50, '0912111001', '2024-03-10', 'DANG_O'),
    (2, 'P0602', 'Trần Thị Bích', 72.00, '0912111002', '2024-04-15', 'DANG_O'),
    (3, 'P0805', 'Lê Minh Cường', 85.00, '0912111003', '2024-05-20', 'DANG_O'),
    (4, 'P1002', 'Phạm Thu Dung', 55.00, '0912111004', '2024-06-01', 'DANG_O'),
    (5, 'P1205', 'Hoàng Văn Dũng', 75.50, '0912111005', '2024-07-12', 'DANG_O'),
    (6, 'P1408', 'Vũ Thị Lan Hương', 92.40, '0912111006', '2024-08-05', 'DANG_O'),
    (7, 'P1603', 'Đặng Quốc Khánh', 105.00, '0912111007', '2024-09-18', 'DANG_O'),
    (8, 'P1804', 'Bùi Đức Long', 80.00, '0912111008', '2025-01-10', 'DANG_O'),
    (9, 'P2006', 'Đỗ Thị Mai', 68.25, '0912111009', '2025-02-22', 'DANG_O'),
    (10, 'P2201', 'Ngô Thanh Nam', 110.00, '0912111010', '2025-05-14', 'DANG_O'),
    (11, 'P2502', 'Dương Quang Phong', 120.00, '0912111011', '2025-08-01', 'DANG_O'),
    (12, 'P0602', 'Lý Văn Sơn', 72.00, '0912111012', '2023-02-01', 'NGUNG_SU_DUNG');

-- 3.3. Nhân khẩu mẫu (mỗi hộ DANG_O có đúng 1 Chủ hộ khớp ho_khau.ten_chu_ho)
INSERT INTO nhan_khau (id, ho_khau_id, ho_ten, ngay_sinh, gioi_tinh, cccd, quan_he_chu_ho, nghe_nghiep, trang_thai) VALUES
    (1, 1, 'Nguyễn Văn An', '1985-04-12', 'NAM', '001085001001', 'Chủ hộ', 'Kỹ sư xây dựng', 'THUONG_TRU'),
    (2, 1, 'Trần Thị Hà', '1988-09-20', 'NU', '001188001002', 'Vợ/Chồng', 'Kế toán', 'THUONG_TRU'),
    (3, 1, 'Nguyễn Minh Khôi', '2016-06-15', 'NAM', NULL, 'Con', 'Học sinh', 'THUONG_TRU'),
    (4, 2, 'Trần Thị Bích', '1990-02-18', 'NU', '001190002001', 'Chủ hộ', 'Giáo viên', 'THUONG_TRU'),
    (5, 2, 'Phạm Văn Hải', '1989-11-05', 'NAM', '001089002002', 'Vợ/Chồng', 'Nhân viên kinh doanh', 'THUONG_TRU'),
    (6, 3, 'Lê Minh Cường', '1982-07-30', 'NAM', '001082003001', 'Chủ hộ', 'Kỹ sư CNTT', 'THUONG_TRU'),
    (7, 3, 'Nguyễn Thị Linh', '1985-03-14', 'NU', '001185003002', 'Vợ/Chồng', 'Dược sĩ', 'THUONG_TRU'),
    (8, 3, 'Lê Bảo Ngọc', '2019-10-02', 'NU', NULL, 'Con', 'Học sinh', 'THUONG_TRU'),
    (9, 4, 'Phạm Thu Dung', '1994-12-08', 'NU', '001194004001', 'Chủ hộ', 'Thiết kế đồ họa', 'THUONG_TRU'),
    (10, 4, 'Phạm Minh Tuấn', '1999-05-19', 'NAM', '001099004002', 'Khác', 'Sinh viên', 'TAM_TRU'),
    (11, 5, 'Hoàng Văn Dũng', '1978-08-25', 'NAM', '001078005001', 'Chủ hộ', 'Bác sĩ', 'THUONG_TRU'),
    (12, 5, 'Lê Thị Nga', '1981-01-11', 'NU', '001181005002', 'Vợ/Chồng', 'Nhân viên văn phòng', 'THUONG_TRU'),
    (13, 5, 'Hoàng Anh Đức', '2005-09-09', 'NAM', '001205005003', 'Con', 'Sinh viên', 'TAM_VANG'),
    (14, 6, 'Vũ Thị Lan Hương', '1987-06-17', 'NU', '001187006001', 'Chủ hộ', 'Chuyên viên ngân hàng', 'THUONG_TRU'),
    (15, 6, 'Đinh Văn Hùng', '1986-04-03', 'NAM', '001086006002', 'Vợ/Chồng', 'Kiến trúc sư', 'THUONG_TRU'),
    (16, 7, 'Đặng Quốc Khánh', '1980-11-28', 'NAM', '001080007001', 'Chủ hộ', 'Quản lý dự án', 'THUONG_TRU'),
    (17, 7, 'Nguyễn Thị Phương', '1983-07-07', 'NU', '001183007002', 'Vợ/Chồng', 'Luật sư', 'THUONG_TRU'),
    (18, 8, 'Bùi Đức Long', '1991-03-21', 'NAM', '001091008001', 'Chủ hộ', 'Lập trình viên', 'THUONG_TRU'),
    (19, 9, 'Đỗ Thị Mai', '1993-08-14', 'NU', '001193009001', 'Chủ hộ', 'Biên tập viên', 'THUONG_TRU'),
    (20, 10, 'Ngô Thanh Nam', '1976-10-05', 'NAM', '001076010001', 'Chủ hộ', 'Kinh doanh tự do', 'THUONG_TRU'),
    (21, 10, 'Trần Thị Oanh', '1979-12-22', 'NU', '001179010002', 'Vợ/Chồng', 'Kinh doanh tự do', 'THUONG_TRU'),
    (22, 11, 'Dương Quang Phong', '1984-05-01', 'NAM', '001084011001', 'Chủ hộ', 'Giám đốc kỹ thuật', 'THUONG_TRU'),
    (23, 11, 'Lê Thị Quỳnh', '1987-09-16', 'NU', '001187011002', 'Vợ/Chồng', 'Giảng viên', 'THUONG_TRU'),
    (24, 12, 'Lý Văn Sơn', '1975-02-10', 'NAM', '001075012001', 'Chủ hộ', 'Kinh doanh', 'KHONG_CON_CU_TRU');

-- 3.4. Lịch sử biến động nhân khẩu mẫu (CHUYEN_DI, CHUYEN_DEN, TAM_TRU, TAM_VANG)
INSERT INTO bien_dong_nhan_khau (id, nhan_khau_id, ho_khau_id, loai_bien_dong, tu_ngay, den_ngay, noi_den_di, ly_do, nguoi_ghi_nhan_id) VALUES
    (1, 24, 12, 'CHUYEN_DI', '2024-03-31', NULL, 'Quận Cầu Giấy, Hà Nội', 'Chuyển nhượng căn hộ P0602', 2),
    (2, 4, 2, 'CHUYEN_DEN', '2024-04-15', NULL, 'Quận Thanh Xuân, Hà Nội', 'Hộ mới nhận bàn giao căn hộ P0602', 2),
    (3, 10, 4, 'TAM_TRU', '2026-09-01', '2027-06-30', 'TP. Hải Phòng', 'Em trai lên Hà Nội học đại học', 2),
    (4, 13, 5, 'TAM_VANG', '2026-10-15', '2027-03-15', 'TP. Hồ Chí Minh', 'Thực tập sinh tại chi nhánh phía Nam', 2);

-- 3.5. Danh mục khoản thu mẫu (2 khoản bắt buộc: Phí dịch vụ 5.000đ/m², Phí quản lý 7.000đ/m² + 1 đợt tự nguyện)
INSERT INTO khoan_thu (id, ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, don_gia, ngay_hieu_luc, ngay_ket_thuc, trang_thai, mo_ta) VALUES
    (1, 'PDV', 'Phí dịch vụ chung cư', 'BAT_BUOC', 5000.00, '2026-01-01', NULL, 'DANG_AP_DUNG', 'Phí dịch vụ vận hành chung cư BlueMoon (5.000 đ/m²/tháng)'),
    (2, 'PQL', 'Phí quản lý chung cư', 'BAT_BUOC', 7000.00, '2026-01-01', NULL, 'DANG_AP_DUNG', 'Phí quản lý tòa nhà chung cư BlueMoon (7.000 đ/m²/tháng)'),
    (3, 'QVN2026', 'Quỹ Vì người nghèo năm 2026', 'TU_NGUYEN', 0.00, '2026-11-01', '2026-12-31', 'DANG_AP_DUNG', 'Đợt vận động đóng góp tự nguyện ủng hộ Quỹ Vì người nghèo cuối năm 2026');

-- 3.6. Kỳ thu mẫu (Tháng 11/2026)
INSERT INTO ky_thu (id, thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu) VALUES
    (1, 11, 2026, '2026-11-25', '2026-11-01', 2, 'Kỳ thu phí bắt buộc tháng 11/2026');

-- 3.7. Phiếu thu mẫu tháng 11/2026 (22 bản ghi = 11 hộ DANG_O x 2 khoản thu bắt buộc)
INSERT INTO phieu_thu (id, ky_thu_id, ho_khau_id, khoan_thu_id, don_gia_ap_dung, dien_tich_ap_dung, so_tien_phai_nop, so_tien_da_nop, trang_thai) VALUES
    (1, 1, 1, 1, 5000.00, 65.50, 327500.00, 327500.00, 'DA_NOP'),
    (2, 1, 1, 2, 7000.00, 65.50, 458500.00, 458500.00, 'DA_NOP'),
    (3, 1, 2, 1, 5000.00, 72.00, 360000.00, 360000.00, 'DA_NOP'),
    (4, 1, 2, 2, 7000.00, 72.00, 504000.00, 504000.00, 'DA_NOP'),
    (5, 1, 3, 1, 5000.00, 85.00, 425000.00, 425000.00, 'DA_NOP'),
    (6, 1, 3, 2, 7000.00, 85.00, 595000.00, 595000.00, 'DA_NOP'),
    (7, 1, 4, 1, 5000.00, 55.00, 275000.00, 275000.00, 'DA_NOP'),
    (8, 1, 4, 2, 7000.00, 55.00, 385000.00, 385000.00, 'DA_NOP'),
    (9, 1, 5, 1, 5000.00, 75.50, 377500.00, 377500.00, 'DA_NOP'),
    (10, 1, 5, 2, 7000.00, 75.50, 528500.00, 528500.00, 'DA_NOP'),
    (11, 1, 6, 1, 5000.00, 92.40, 462000.00, 462000.00, 'DA_NOP'),
    (12, 1, 6, 2, 7000.00, 92.40, 646800.00, 646800.00, 'DA_NOP'),
    (13, 1, 7, 1, 5000.00, 105.00, 525000.00, 525000.00, 'DA_NOP'),
    (14, 1, 7, 2, 7000.00, 105.00, 735000.00, 735000.00, 'DA_NOP'),
    (15, 1, 8, 1, 5000.00, 80.00, 400000.00, 400000.00, 'DA_NOP'),
    (16, 1, 8, 2, 7000.00, 80.00, 560000.00, 200000.00, 'NOP_MOT_PHAN'),
    (17, 1, 9, 1, 5000.00, 68.25, 341250.00, 150000.00, 'NOP_MOT_PHAN'),
    (18, 1, 9, 2, 7000.00, 68.25, 477750.00, 0.00, 'CHUA_NOP'),
    (19, 1, 10, 1, 5000.00, 110.00, 550000.00, 0.00, 'CHUA_NOP'),
    (20, 1, 10, 2, 7000.00, 110.00, 770000.00, 0.00, 'CHUA_NOP'),
    (21, 1, 11, 1, 5000.00, 120.00, 600000.00, 0.00, 'CHUA_NOP'),
    (22, 1, 11, 2, 7000.00, 120.00, 840000.00, 0.00, 'CHUA_NOP');

-- 3.8. Giao dịch nộp tiền & biên lai mẫu (gồm thu bắt buộc đủ/một phần, 3 khoản tự nguyện và 1 phiếu DA_HUY)
INSERT INTO nop_tien (id, ma_bien_lai, phieu_thu_id, ho_khau_id, khoan_thu_id, nguoi_nop, so_tien_nop, ngay_nop, hinh_thuc, nguoi_thu_id, trang_thai, ly_do_dieu_chinh) VALUES
    (1, 'BL-202611-0001', 1, 1, 1, 'Nguyễn Văn An', 327500.00, '2026-11-11', 'TIEN_MAT', 3, 'HOP_LE', NULL),
    (2, 'BL-202611-0002', 2, 1, 2, 'Nguyễn Văn An', 458500.00, '2026-11-11', 'TIEN_MAT', 3, 'HOP_LE', NULL),
    (3, 'BL-202611-0003', 3, 2, 1, 'Trần Thị Bích', 360000.00, '2026-11-12', 'CHUYEN_KHOAN', 3, 'HOP_LE', NULL),
    (4, 'BL-202611-0004', 4, 2, 2, 'Trần Thị Bích', 504000.00, '2026-11-12', 'CHUYEN_KHOAN', 3, 'HOP_LE', NULL),
    (5, 'BL-202611-0005', 5, 3, 1, 'Lê Minh Cường', 425000.00, '2026-11-13', 'TIEN_MAT', 3, 'HOP_LE', NULL),
    (6, 'BL-202611-0006', 6, 3, 2, 'Lê Minh Cường', 595000.00, '2026-11-13', 'TIEN_MAT', 3, 'HOP_LE', NULL),
    (7, 'BL-202611-0007', 7, 4, 1, 'Phạm Thu Dung', 275000.00, '2026-11-14', 'CHUYEN_KHOAN', 3, 'HOP_LE', NULL),
    (8, 'BL-202611-0008', 8, 4, 2, 'Phạm Thu Dung', 385000.00, '2026-11-14', 'CHUYEN_KHOAN', 3, 'HOP_LE', NULL),
    (9, 'BL-202611-0009', 9, 5, 1, 'Hoàng Văn Dũng', 377500.00, '2026-11-15', 'TIEN_MAT', 3, 'HOP_LE', NULL),
    (10, 'BL-202611-0010', 10, 5, 2, 'Hoàng Văn Dũng', 528500.00, '2026-11-15', 'TIEN_MAT', 3, 'HOP_LE', NULL),
    (11, 'BL-202611-0011', 11, 6, 1, 'Vũ Thị Lan Hương', 462000.00, '2026-11-16', 'CHUYEN_KHOAN', 3, 'HOP_LE', NULL),
    (12, 'BL-202611-0012', 12, 6, 2, 'Vũ Thị Lan Hương', 646800.00, '2026-11-16', 'CHUYEN_KHOAN', 3, 'HOP_LE', NULL),
    (13, 'BL-202611-0013', 13, 7, 1, 'Đặng Quốc Khánh', 525000.00, '2026-11-17', 'TIEN_MAT', 3, 'HOP_LE', NULL),
    (14, 'BL-202611-0014', 14, 7, 2, 'Đặng Quốc Khánh', 735000.00, '2026-11-17', 'TIEN_MAT', 3, 'HOP_LE', NULL),
    (15, 'BL-202611-0015', 15, 8, 1, 'Bùi Đức Long', 400000.00, '2026-11-18', 'CHUYEN_KHOAN', 3, 'HOP_LE', NULL),
    (16, 'BL-202611-0016', 16, 8, 2, 'Bùi Đức Long', 200000.00, '2026-11-18', 'CHUYEN_KHOAN', 3, 'HOP_LE', NULL),
    (17, 'BL-202611-0017', 17, 9, 1, 'Đỗ Thị Mai', 150000.00, '2026-11-19', 'TIEN_MAT', 3, 'HOP_LE', NULL),
    (18, 'BL-202611-0018', NULL, 1, 3, 'Nguyễn Văn An', 200000.00, '2026-11-15', 'TIEN_MAT', 3, 'HOP_LE', NULL),
    (19, 'BL-202611-0019', NULL, 3, 3, 'Lê Minh Cường', 500000.00, '2026-11-18', 'CHUYEN_KHOAN', 3, 'HOP_LE', NULL),
    (20, 'BL-202611-0020', NULL, 6, 3, 'Vũ Thị Lan Hương', 300000.00, '2026-11-20', 'CHUYEN_KHOAN', 3, 'HOP_LE', NULL),
    (21, 'BL-202611-0021', 16, 8, 2, 'Bùi Đức Long', 560000.00, '2026-11-17', 'TIEN_MAT', 3, 'DA_HUY', 'Nhập nhầm toàn bộ số tiền thay vì mức hộ nộp một phần 200.000đ, hủy để lập lại phiếu thu đúng');

-- 3.9. Nhật ký thao tác mẫu (Audit Log)
INSERT INTO audit_log (user_id, hanh_dong, doi_tuong, doi_tuong_id, gia_tri_truoc, gia_tri_sau, ly_do) VALUES
    (1, 'CREATE', 'users', 2, NULL, '{"username":"bqt_member","role":"THANH_VIEN_BQT","trang_thai":"HOAT_DONG"}', 'Khởi tạo tài khoản Thành viên BQT'),
    (2, 'CREATE', 'ky_thu', 1, NULL, '{"thang":11,"nam":2026,"han_nop":"2026-11-25","so_phieu_thu":22}', 'Lập kỳ thu phí tháng 11/2026'),
    (3, 'CANCEL', 'nop_tien', 21, '{"ma_bien_lai":"BL-202611-0021","so_tien_nop":560000,"trang_thai":"HOP_LE"}', '{"ma_bien_lai":"BL-202611-0021","trang_thai":"DA_HUY"}', 'Nhập nhầm toàn bộ số tiền thay vì mức hộ nộp một phần 200.000đ, hủy để lập lại phiếu thu đúng'),
    (3, 'CREATE', 'nop_tien', 16, NULL, '{"ma_bien_lai":"BL-202611-0016","phieu_thu_id":16,"so_tien_nop":200000}', 'Ghi nhận hộ P1804 nộp một phần phí quản lý tháng 11/2026');
