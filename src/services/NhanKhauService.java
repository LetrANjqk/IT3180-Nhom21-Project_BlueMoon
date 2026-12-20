package services;

import models.BienDongNhanKhau;
import models.NhanKhau;
import utils.ExcelExporter;
import utils.MysqlConnection;
import utils.SessionManager;

import java.io.File;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Tầng nghiệp vụ Quản lý Nhân khẩu trong hộ, Đổi chủ hộ (UC05 - R1),
 * Biến động nhân khẩu (UC06 - R2) và Báo cáo nhân khẩu (UC07 - R2).
 *
 * Giữ nguyên 100% tương thích với NhanKhauController (UC05) và không sửa src/models/*.
 * Mọi lời gọi xuất Excel dùng phương thức tĩnh ExcelExporter.exportTable(...).
 */
public class NhanKhauService {
    private static final String ROLE_TRUONG_BQT = "TRUONG_BQT";
    private static final String ROLE_THANH_VIEN_BQT = "THANH_VIEN_BQT";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final Set<String> VALID_LOAI_BIEN_DONG = Set.of(
            "SINH_MOI", "CHUYEN_DEN", "CHUYEN_DI", "QUA_DOI", "TAM_TRU", "TAM_VANG"
    );
    private static final Set<String> VALID_TRANG_THAI_NK = Set.of(
            "THUONG_TRU", "TAM_TRU", "TAM_VANG", "KHONG_CON_CU_TRU"
    );

    private final AuditLogService auditLogService = new AuditLogService();

    // =========================================================================
    // DTO nội bộ cho UC06 (Biến động) & UC07 (Báo cáo)
    // =========================================================================

    public static class BienDongView {
        private final int id;
        private final int nhanKhauId;
        private final int hoKhauId;
        private final String maCanHo;
        private final String hoTen;
        private final String loaiBienDong;
        private final LocalDate tuNgay;
        private final LocalDate denNgay;
        private final String noiDenDi;
        private final String lyDo;
        private final String nguoiGhiNhan;
        private final LocalDateTime createdAt;

        public BienDongView(int id, int nhanKhauId, int hoKhauId, String maCanHo, String hoTen,
                            String loaiBienDong, LocalDate tuNgay, LocalDate denNgay,
                            String noiDenDi, String lyDo, String nguoiGhiNhan, LocalDateTime createdAt) {
            this.id = id;
            this.nhanKhauId = nhanKhauId;
            this.hoKhauId = hoKhauId;
            this.maCanHo = maCanHo;
            this.hoTen = hoTen;
            this.loaiBienDong = loaiBienDong;
            this.tuNgay = tuNgay;
            this.denNgay = denNgay;
            this.noiDenDi = noiDenDi;
            this.lyDo = lyDo;
            this.nguoiGhiNhan = nguoiGhiNhan;
            this.createdAt = createdAt;
        }

        public int getId() { return id; }
        public int getNhanKhauId() { return nhanKhauId; }
        public int getHoKhauId() { return hoKhauId; }
        public String getMaCanHo() { return maCanHo; }
        public String getHoTen() { return hoTen; }
        public String getLoaiBienDong() { return loaiBienDong; }
        public LocalDate getTuNgay() { return tuNgay; }
        public LocalDate getDenNgay() { return denNgay; }
        public String getNoiDenDi() { return noiDenDi; }
        public String getLyDo() { return lyDo; }
        public String getNguoiGhiNhan() { return nguoiGhiNhan; }
        public LocalDateTime getCreatedAt() { return createdAt; }
    }

    public static class BaoCaoNhanKhauRow {
        private final String maCanHo;
        private final String hoTen;
        private final LocalDate ngaySinh;
        private final String gioiTinh;
        private final String cccd;
        private final String quanHeChuHo;
        private final String ngheNghiep;
        private final String trangThai;

        public BaoCaoNhanKhauRow(String maCanHo, String hoTen, LocalDate ngaySinh, String gioiTinh,
                                 String cccd, String quanHeChuHo, String ngheNghiep, String trangThai) {
            this.maCanHo = maCanHo;
            this.hoTen = hoTen;
            this.ngaySinh = ngaySinh;
            this.gioiTinh = gioiTinh;
            this.cccd = cccd;
            this.quanHeChuHo = quanHeChuHo;
            this.ngheNghiep = ngheNghiep;
            this.trangThai = trangThai;
        }

        public String getMaCanHo() { return maCanHo; }
        public String getHoTen() { return hoTen; }
        public LocalDate getNgaySinh() { return ngaySinh; }
        public String getGioiTinh() { return gioiTinh; }
        public String getCccd() { return cccd; }
        public String getQuanHeChuHo() { return quanHeChuHo; }
        public String getNgheNghiep() { return ngheNghiep; }
        public String getTrangThai() { return trangThai; }
    }

    public static class BaoCaoNhanKhauSummary {
        private final int tongHoDangO;
        private final int tongThuongTru;
        private final int tongTamTru;
        private final int tongTamVang;
        private final int tongKhongConCuTru;
        private final List<BaoCaoNhanKhauRow> danhSachChiTiet;

        public BaoCaoNhanKhauSummary(int tongHoDangO, int tongThuongTru, int tongTamTru,
                                     int tongTamVang, int tongKhongConCuTru,
                                     List<BaoCaoNhanKhauRow> danhSachChiTiet) {
            this.tongHoDangO = tongHoDangO;
            this.tongThuongTru = tongThuongTru;
            this.tongTamTru = tongTamTru;
            this.tongTamVang = tongTamVang;
            this.tongKhongConCuTru = tongKhongConCuTru;
            this.danhSachChiTiet = danhSachChiTiet;
        }

        public int getTongHoDangO() { return tongHoDangO; }
        public int getTongThuongTru() { return tongThuongTru; }
        public int getTongTamTru() { return tongTamTru; }
        public int getTongTamVang() { return tongTamVang; }
        public int getTongKhongConCuTru() { return tongKhongConCuTru; }
        public int getTongDangCuTru() { return tongThuongTru + tongTamTru + tongTamVang; }
        public List<BaoCaoNhanKhauRow> getDanhSachChiTiet() { return danhSachChiTiet; }
    }

    // =========================================================================
    // Kiểm tra phân quyền 2 lớp (UC04–UC07: chỉ TRUONG_BQT & THANH_VIEN_BQT)
    // =========================================================================

    private void requireBqtRole() {
        if (!SessionManager.hasRole(ROLE_TRUONG_BQT) && !SessionManager.hasRole(ROLE_THANH_VIEN_BQT)) {
            throw new SecurityException("Bạn không có quyền thực hiện thao tác quản lý Nhân khẩu.");
        }
    }

    // =========================================================================
    // UC05: Quản lý Nhân khẩu trong hộ & Đổi chủ hộ
    // =========================================================================

    public List<NhanKhau> getNhanKhauByHo(int hoKhauId) {
        requireBqtRole();
        String sql = "SELECT id, ho_khau_id, ho_ten, ngay_sinh, gioi_tinh, cccd, quan_he_chu_ho, "
                   + "nghe_nghiep, trang_thai, updated_at FROM nhan_khau "
                   + "WHERE ho_khau_id = ? AND trang_thai <> 'KHONG_CON_CU_TRU' "
                   + "ORDER BY CASE WHEN quan_he_chu_ho = 'Chủ hộ' THEN 0 ELSE 1 END, ho_ten ASC";
        List<NhanKhau> list = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, hoKhauId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapNhanKhau(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi truy vấn danh sách nhân khẩu: " + e.getMessage(), e);
        }
        return list;
    }

    public int createNhanKhau(NhanKhau nk) {
        requireBqtRole();
        validateNhanKhau(nk);
        int userId = SessionManager.getCurrentUserId();

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            ensureHoKhauActive(conn, nk.getHoKhauId());

            boolean isChuHoMoi = isQuanHeChuHo(nk.getQuanHeChuHo());
            boolean daCoChuHo = existsActiveChuHo(conn, nk.getHoKhauId(), null);
            if (isChuHoMoi && daCoChuHo) {
                throw new IllegalArgumentException("Hộ gia đình đã có Chủ hộ. Vui lòng dùng chức năng Đổi chủ hộ.");
            }
            if (!isChuHoMoi && !daCoChuHo) {
                throw new IllegalArgumentException("Hộ chưa có Chủ hộ. Nhân khẩu đầu tiên của hộ phải là 'Chủ hộ'.");
            }

            String cccd = normalizeCccd(nk.getCccd());
            NhanKhau reused = (cccd != null) ? findByCccd(conn, cccd) : null;

            int targetId;
            if (reused != null) {
                if (reused.isDangCuTru()) {
                    throw new IllegalArgumentException("Số CCCD '" + cccd + "' đang cư trú tại một hộ khác.");
                }
                targetId = reused.getId();
                String updateSql = "UPDATE nhan_khau SET ho_khau_id = ?, ho_ten = ?, ngay_sinh = ?, gioi_tinh = ?, "
                                 + "quan_he_chu_ho = ?, nghe_nghiep = ?, trang_thai = ? WHERE id = ?";
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setInt(1, nk.getHoKhauId());
                    ps.setString(2, nk.getHoTen().trim());
                    ps.setDate(3, Date.valueOf(nk.getNgaySinh()));
                    ps.setString(4, nk.getGioiTinh().trim());
                    ps.setString(5, nk.getQuanHeChuHo().trim());
                    ps.setString(6, nk.getNgheNghiep() != null ? nk.getNgheNghiep().trim() : null);
                    ps.setString(7, nk.getTrangThai());
                    ps.setInt(8, targetId);
                    ps.executeUpdate();
                }
                nk.setId(targetId);
                auditLogService.log(
                    conn, userId, AuditLogService.ACTION_UPDATE, "nhan_khau", targetId,
                    reused.toAuditJson(), nk.toAuditJson(), "Cập nhật lại hồ sơ nhân khẩu quay lại/chuyển hộ (UC05)"
                );
            } else {
                targetId = insertNhanKhauRow(conn, nk, cccd);
                nk.setId(targetId);
                auditLogService.log(
                    conn, userId, AuditLogService.ACTION_CREATE, "nhan_khau", targetId,
                    null, nk.toAuditJson(), "Thêm nhân khẩu mới (UC05)"
                );
            }

            if (nk.isChuHo()) {
                syncTenChuHo(conn, nk.getHoKhauId(), nk.getHoTen().trim());
            }

            conn.commit();
            return targetId;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi thêm nhân khẩu: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommitAndClose(conn);
        }
    }

    public void updateNhanKhau(NhanKhau nk) {
        requireBqtRole();
        if (nk == null || nk.getId() <= 0) {
            throw new IllegalArgumentException("Nhân khẩu cần cập nhật không hợp lệ.");
        }
        validateNhanKhau(nk);
        int userId = SessionManager.getCurrentUserId();

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            NhanKhau before = findById(conn, nk.getId());
            if (before == null) {
                throw new IllegalArgumentException("Không tìm thấy nhân khẩu ID = " + nk.getId());
            }

            String cccd = normalizeCccd(nk.getCccd());
            if (cccd != null) {
                NhanKhau existingByCccd = findByCccd(conn, cccd);
                if (existingByCccd != null && existingByCccd.getId() != nk.getId()) {
                    throw new IllegalArgumentException("Số CCCD '" + cccd + "' đã thuộc về nhân khẩu khác.");
                }
            }

            boolean wasChuHo = before.isChuHo();
            boolean isChuHoNow = isQuanHeChuHo(nk.getQuanHeChuHo());

            if (wasChuHo != isChuHoNow) {
                throw new IllegalStateException("Không thể thay đổi vai trò Chủ hộ trực tiếp. Vui lòng dùng chức năng Đổi chủ hộ.");
            }

            String sql = "UPDATE nhan_khau SET ho_ten = ?, ngay_sinh = ?, gioi_tinh = ?, cccd = ?, "
                       + "quan_he_chu_ho = ?, nghe_nghiep = ?, trang_thai = ? WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, nk.getHoTen().trim());
                ps.setDate(2, Date.valueOf(nk.getNgaySinh()));
                ps.setString(3, nk.getGioiTinh().trim());
                if (cccd != null) {
                    ps.setString(4, cccd);
                } else {
                    ps.setNull(4, Types.VARCHAR);
                }
                ps.setString(5, nk.getQuanHeChuHo().trim());
                ps.setString(6, nk.getNgheNghiep() != null ? nk.getNgheNghiep().trim() : null);
                ps.setString(7, nk.getTrangThai());
                ps.setInt(8, nk.getId());
                ps.executeUpdate();
            }

            auditLogService.log(
                conn, userId, AuditLogService.ACTION_UPDATE, "nhan_khau", nk.getId(),
                before.toAuditJson(), nk.toAuditJson(), "Cập nhật thông tin nhân khẩu (UC05)"
            );

            if (wasChuHo && !nk.getHoTen().trim().equals(before.getHoTen())) {
                syncTenChuHo(conn, before.getHoKhauId(), nk.getHoTen().trim());
                auditLogService.log(
                    conn, userId, AuditLogService.ACTION_UPDATE, "ho_khau", before.getHoKhauId(),
                    "{\"ten_chu_ho\":\"" + escapeJson(before.getHoTen()) + "\"}",
                    "{\"ten_chu_ho\":\"" + escapeJson(nk.getHoTen().trim()) + "\"}",
                    "Đồng bộ tên chủ hộ khi sửa nhân khẩu Chủ hộ (UC05)"
                );
            }

            conn.commit();
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi cập nhật nhân khẩu: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommitAndClose(conn);
        }
    }

    public void changeChuHo(int hoKhauId, int newChuHoId, String quanHeMoiChoChuHoCu) {
        requireBqtRole();
        int userId = SessionManager.getCurrentUserId();
        String relForOld = (quanHeMoiChoChuHoCu != null && !quanHeMoiChoChuHoCu.isBlank())
                ? quanHeMoiChoChuHoCu.trim() : "Thành viên";

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            changeChuHoInternal(conn, hoKhauId, newChuHoId, relForOld, userId);

            conn.commit();
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi đổi chủ hộ: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommitAndClose(conn);
        }
    }

    public void deleteNhanKhau(int nhanKhauId, Integer newChuHoId, String lyDo) {
        requireBqtRole();
        int userId = SessionManager.getCurrentUserId();

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            NhanKhau target = findById(conn, nhanKhauId);
            if (target == null) {
                throw new IllegalArgumentException("Không tìm thấy nhân khẩu ID = " + nhanKhauId);
            }

            if (target.isChuHo()) {
                int otherActiveCount = countOtherActiveResidents(conn, target.getHoKhauId(), nhanKhauId);
                if (otherActiveCount > 0) {
                    if (newChuHoId == null || newChuHoId <= 0 || newChuHoId == nhanKhauId) {
                        throw new IllegalStateException("Nhân khẩu này là Chủ hộ. Vui lòng chỉ định Chủ hộ mới trước khi xóa.");
                    }
                    changeChuHoInternal(conn, target.getHoKhauId(), newChuHoId, "Khác", userId);
                }
            }

            boolean hasBienDong = hasBienDongHistory(conn, nhanKhauId);
            if (hasBienDong) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE nhan_khau SET trang_thai = 'KHONG_CON_CU_TRU', quan_he_chu_ho = 'Khác' WHERE id = ?")) {
                    ps.setInt(1, nhanKhauId);
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM nhan_khau WHERE id = ?")) {
                    ps.setInt(1, nhanKhauId);
                    ps.executeUpdate();
                }
            }

            auditLogService.log(
                conn, userId, AuditLogService.ACTION_DELETE, "nhan_khau", nhanKhauId,
                target.toAuditJson(), null,
                (lyDo != null && !lyDo.isBlank()) ? lyDo.trim() : "Xóa / ngừng cư trú nhân khẩu (UC05)"
            );

            conn.commit();
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi xóa nhân khẩu: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommitAndClose(conn);
        }
    }

    // =========================================================================
    // UC06: Ghi nhận & Tra cứu Biến động nhân khẩu
    // =========================================================================

    /**
     * Lấy lịch sử biến động nhân khẩu theo bộ lọc tùy chọn.
     */
    public List<BienDongView> getBienDongHistory(Integer hoKhauId, String loaiBienDong,
                                                 LocalDate tuNgay, LocalDate denNgay) {
        requireBqtRole();
        if (tuNgay != null && denNgay != null && denNgay.isBefore(tuNgay)) {
            throw new IllegalArgumentException("Khoảng ngày không hợp lệ (Đến ngày phải lớn hơn hoặc bằng Từ ngày).");
        }
        StringBuilder sql = new StringBuilder(
                "SELECT bd.id, bd.nhan_khau_id, bd.ho_khau_id, hk.ma_can_ho, nk.ho_ten, "
              + "bd.loai_bien_dong, bd.tu_ngay, bd.den_ngay, bd.noi_den_di, bd.ly_do, "
              + "u.ho_ten AS nguoi_ghi_nhan, bd.created_at "
              + "FROM bien_dong_nhan_khau bd "
              + "JOIN nhan_khau nk ON nk.id = bd.nhan_khau_id "
              + "JOIN ho_khau hk ON hk.id = bd.ho_khau_id "
              + "JOIN users u ON u.id = bd.nguoi_ghi_nhan_id "
              + "WHERE 1=1"
        );
        List<Object> params = new ArrayList<>();

        if (hoKhauId != null && hoKhauId > 0) {
            sql.append(" AND bd.ho_khau_id = ?");
            params.add(hoKhauId);
        }
        if (loaiBienDong != null && !loaiBienDong.isBlank() && !"ALL".equalsIgnoreCase(loaiBienDong.trim())) {
            sql.append(" AND bd.loai_bien_dong = ?");
            params.add(loaiBienDong.trim().toUpperCase());
        }
        if (tuNgay != null) {
            sql.append(" AND bd.tu_ngay >= ?");
            params.add(Date.valueOf(tuNgay));
        }
        if (denNgay != null) {
            sql.append(" AND bd.tu_ngay <= ?");
            params.add(Date.valueOf(denNgay));
        }
        sql.append(" ORDER BY bd.tu_ngay DESC, bd.id DESC");

        List<BienDongView> list = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date dTu = rs.getDate("tu_ngay");
                    Date dDen = rs.getDate("den_ngay");
                    Timestamp ts = rs.getTimestamp("created_at");
                    list.add(new BienDongView(
                            rs.getInt("id"),
                            rs.getInt("nhan_khau_id"),
                            rs.getInt("ho_khau_id"),
                            rs.getString("ma_can_ho"),
                            rs.getString("ho_ten"),
                            rs.getString("loai_bien_dong"),
                            dTu != null ? dTu.toLocalDate() : null,
                            dDen != null ? dDen.toLocalDate() : null,
                            rs.getString("noi_den_di"),
                            rs.getString("ly_do"),
                            rs.getString("nguoi_ghi_nhan"),
                            ts != null ? ts.toLocalDateTime() : null
                    ));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi truy vấn lịch sử biến động nhân khẩu: " + e.getMessage(), e);
        }
        return list;
    }

    /**
     * Ghi nhận biến động nhân khẩu (UC06) trong 1 Transaction:
     * 1. Tự động cập nhật nhan_khau.trang_thai tương ứng với loai_bien_dong.
     * 2. Nếu Chủ hộ chuyển đi / qua đời và hộ còn nhân khẩu khác đang cư trú,
     *    bắt buộc truyền newChuHoId để đổi chủ hộ và đồng bộ ho_khau.ten_chu_ho.
     * 3. Ghi Audit Log cho biến động, nhân khẩu và hộ khẩu (nếu đổi chủ hộ).
     */
    public int recordBienDong(BienDongNhanKhau bd, Integer newChuHoId, String quanHeMoiChoChuHoCu) {
        requireBqtRole();
        validateBienDong(bd);
        int userId = SessionManager.getCurrentUserId();
        String loai = bd.getLoaiBienDong().trim().toUpperCase();
        if ("SINH_MOI".equals(loai) || "CHUYEN_DEN".equals(loai)) {
            throw new IllegalArgumentException(
                    "Biến động " + formatLoaiBienDong(loai) + " áp dụng cho nhân khẩu mới. Vui lòng dùng recordBienDongNhanKhauMoi(...)."
            );
        }
        String newTrangThai = mapLoaiBienDongToTrangThai(loai);

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            NhanKhau before = findById(conn, bd.getNhanKhauId());
            if (before == null) {
                throw new IllegalArgumentException("Không tìm thấy nhân khẩu ID = " + bd.getNhanKhauId());
            }
            ensureHoKhauActive(conn, before.getHoKhauId());
            if ("KHONG_CON_CU_TRU".equals(newTrangThai) && !before.isDangCuTru()) {
                throw new IllegalStateException("Nhân khẩu này đã ở trạng thái KHÔNG CÒN CƯ TRÚ, không thể ghi nhận " + formatLoaiBienDong(loai) + " lần nữa.");
            }

            // Nếu là biến động làm rời khỏi hộ mà người này là Chủ hộ
            if ("KHONG_CON_CU_TRU".equals(newTrangThai) && before.isChuHo()) {
                int otherActiveCount = countOtherActiveResidents(conn, before.getHoKhauId(), before.getId());
                if (otherActiveCount > 0) {
                    if (newChuHoId == null || newChuHoId <= 0 || newChuHoId == before.getId()) {
                        throw new IllegalStateException(
                                "Chủ hộ " + formatLoaiBienDong(loai).toLowerCase()
                                + " bắt buộc phải chọn Chủ hộ thay thế."
                        );
                    }
                    String relForOld = (quanHeMoiChoChuHoCu != null && !quanHeMoiChoChuHoCu.isBlank())
                            ? quanHeMoiChoChuHoCu.trim() : "Khác";
                    changeChuHoInternal(conn, before.getHoKhauId(), newChuHoId, relForOld, userId);
                }
                // Hạ quan hệ chủ hộ của người rời đi để không còn 2 chủ hộ
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE nhan_khau SET quan_he_chu_ho = 'Khác' WHERE id = ?")) {
                    ps.setInt(1, before.getId());
                    ps.executeUpdate();
                }
            }

            // Cập nhật trạng thái cư trú của nhân khẩu
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE nhan_khau SET trang_thai = ? WHERE id = ?")) {
                ps.setString(1, newTrangThai);
                ps.setInt(2, before.getId());
                ps.executeUpdate();
            }

            // Chuẩn hóa khóa ngoại & người ghi nhận
            bd.setHoKhauId(before.getHoKhauId());
            bd.setLoaiBienDong(loai);
            bd.setNguoiGhiNhanId(userId);

            int bienDongId;
            String insertSql = "INSERT INTO bien_dong_nhan_khau "
                             + "(nhan_khau_id, ho_khau_id, loai_bien_dong, tu_ngay, den_ngay, noi_den_di, ly_do, nguoi_ghi_nhan_id) "
                             + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, bd.getNhanKhauId());
                ps.setInt(2, bd.getHoKhauId());
                ps.setString(3, bd.getLoaiBienDong());
                ps.setDate(4, Date.valueOf(bd.getTuNgay()));
                if (bd.getDenNgay() != null) {
                    ps.setDate(5, Date.valueOf(bd.getDenNgay()));
                } else {
                    ps.setNull(5, Types.DATE);
                }
                ps.setString(6, normalizeBlank(bd.getNoiDenDi()));
                ps.setString(7, normalizeBlank(bd.getLyDo()));
                ps.setInt(8, bd.getNguoiGhiNhanId());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Không lấy được ID biến động nhân khẩu vừa tạo.");
                    }
                    bienDongId = keys.getInt(1);
                }
            }
            bd.setId(bienDongId);

            // Audit Log cho bản ghi biến động
            auditLogService.log(
                conn, userId, AuditLogService.ACTION_CREATE, "bien_dong_nhan_khau", bienDongId,
                null, bd.toAuditJson(), "Ghi nhận biến động " + formatLoaiBienDong(loai) + " (UC06)"
            );

            // Audit Log nếu trạng thái nhân khẩu thay đổi
            if (!newTrangThai.equals(before.getTrangThai())) {
                auditLogService.log(
                    conn, userId, AuditLogService.ACTION_UPDATE, "nhan_khau", before.getId(),
                    "{\"trang_thai\":\"" + before.getTrangThai() + "\"}",
                    "{\"trang_thai\":\"" + newTrangThai + "\"}",
                    "Tự động cập nhật trạng thái cư trú theo biến động " + loai + " (UC06)"
                );
            }

            conn.commit();
            return bienDongId;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi ghi nhận biến động nhân khẩu: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommitAndClose(conn);
        }
    }


    /**
     * Ghi nhận biến động cho NHÂN KHẨU MỚI (SINH_MOI / CHUYEN_DEN / TAM_TRU người ngoài)
     * trong cùng 1 Transaction: tạo mới (hoặc tái sử dụng CCCD KHONG_CON_CU_TRU),
     * đồng bộ ten_chu_ho nếu là 'Chủ hộ', ghi bảng bien_dong_nhan_khau và Audit Log.
     */
    public int recordBienDongNhanKhauMoi(NhanKhau nk, BienDongNhanKhau bd) {
        requireBqtRole();
        if (nk == null) {
            throw new IllegalArgumentException("Thông tin nhân khẩu mới không được rỗng.");
        }
        if (bd == null) {
            throw new IllegalArgumentException("Thông tin biến động không được rỗng.");
        }
        String loai = bd.getLoaiBienDong() != null ? bd.getLoaiBienDong().trim().toUpperCase() : "";
        if (!"SINH_MOI".equals(loai) && !"CHUYEN_DEN".equals(loai) && !"TAM_TRU".equals(loai)) {
            throw new IllegalArgumentException("Chỉ hỗ trợ thêm nhân khẩu mới cho biến động SINH_MOI, CHUYEN_DEN hoặc TAM_TRU.");
        }
        if (!bd.isNgayHopLe()) {
            throw new IllegalArgumentException("Ngày hiệu lực không hợp lệ (Từ ngày bắt buộc và Đến ngày >= Từ ngày).");
        }
        String targetStatus = mapLoaiBienDongToTrangThai(loai);
        nk.setTrangThai(targetStatus);
        validateNhanKhau(nk);

        int userId = SessionManager.getCurrentUserId();
        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            ensureHoKhauActive(conn, nk.getHoKhauId());

            boolean isChuHoMoi = isQuanHeChuHo(nk.getQuanHeChuHo());
            boolean daCoChuHo = existsActiveChuHo(conn, nk.getHoKhauId(), null);
            if (isChuHoMoi && daCoChuHo) {
                throw new IllegalArgumentException("Hộ gia đình đã có Chủ hộ. Vui lòng chọn quan hệ khác hoặc dùng Đổi chủ hộ.");
            }
            if (!isChuHoMoi && !daCoChuHo) {
                throw new IllegalArgumentException("Hộ chưa có Chủ hộ. Nhân khẩu đầu tiên của hộ phải là 'Chủ hộ'.");
            }

            String cccd = normalizeCccd(nk.getCccd());
            NhanKhau reused = (cccd != null) ? findByCccd(conn, cccd) : null;
            int nhanKhauId;
            if (reused != null) {
                if (reused.isDangCuTru()) {
                    throw new IllegalArgumentException("Số CCCD '" + cccd + "' đang cư trú tại một hộ khác.");
                }
                nhanKhauId = reused.getId();
                String updateSql = "UPDATE nhan_khau SET ho_khau_id = ?, ho_ten = ?, ngay_sinh = ?, gioi_tinh = ?, "
                                 + "quan_he_chu_ho = ?, nghe_nghiep = ?, trang_thai = ? WHERE id = ?";
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setInt(1, nk.getHoKhauId());
                    ps.setString(2, nk.getHoTen().trim());
                    ps.setDate(3, Date.valueOf(nk.getNgaySinh()));
                    ps.setString(4, nk.getGioiTinh().trim());
                    ps.setString(5, nk.getQuanHeChuHo().trim());
                    ps.setString(6, normalizeBlank(nk.getNgheNghiep()));
                    ps.setString(7, targetStatus);
                    ps.setInt(8, nhanKhauId);
                    ps.executeUpdate();
                }
                nk.setId(nhanKhauId);
                auditLogService.log(
                    conn, userId, AuditLogService.ACTION_UPDATE, "nhan_khau", nhanKhauId,
                    reused.toAuditJson(), nk.toAuditJson(),
                    "Tái sử dụng hồ sơ CCCD cũ qua biến động " + loai + " (UC06)"
                );
            } else {
                nhanKhauId = insertNhanKhauRow(conn, nk, cccd);
                nk.setId(nhanKhauId);
                auditLogService.log(
                    conn, userId, AuditLogService.ACTION_CREATE, "nhan_khau", nhanKhauId,
                    null, nk.toAuditJson(),
                    "Thêm nhân khẩu mới qua biến động " + loai + " (UC06)"
                );
            }

            if (nk.isChuHo()) {
                syncTenChuHo(conn, nk.getHoKhauId(), nk.getHoTen().trim());
                auditLogService.log(
                    conn, userId, AuditLogService.ACTION_UPDATE, "ho_khau", nk.getHoKhauId(),
                    null, "{\"ten_chu_ho\":\"" + escapeJson(nk.getHoTen().trim()) + "\"}",
                    "Đồng bộ tên chủ hộ khi thêm nhân khẩu Chủ hộ qua UC06"
                );
            }

            bd.setNhanKhauId(nhanKhauId);
            bd.setHoKhauId(nk.getHoKhauId());
            bd.setLoaiBienDong(loai);
            bd.setNguoiGhiNhanId(userId);

            int bienDongId;
            String insertBdSql = "INSERT INTO bien_dong_nhan_khau "
                               + "(nhan_khau_id, ho_khau_id, loai_bien_dong, tu_ngay, den_ngay, noi_den_di, ly_do, nguoi_ghi_nhan_id) "
                               + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insertBdSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, bd.getNhanKhauId());
                ps.setInt(2, bd.getHoKhauId());
                ps.setString(3, bd.getLoaiBienDong());
                ps.setDate(4, Date.valueOf(bd.getTuNgay()));
                if (bd.getDenNgay() != null) {
                    ps.setDate(5, Date.valueOf(bd.getDenNgay()));
                } else {
                    ps.setNull(5, Types.DATE);
                }
                ps.setString(6, normalizeBlank(bd.getNoiDenDi()));
                ps.setString(7, normalizeBlank(bd.getLyDo()));
                ps.setInt(8, bd.getNguoiGhiNhanId());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Không lấy được ID biến động nhân khẩu vừa tạo.");
                    }
                    bienDongId = keys.getInt(1);
                }
            }
            bd.setId(bienDongId);

            auditLogService.log(
                conn, userId, AuditLogService.ACTION_CREATE, "bien_dong_nhan_khau", bienDongId,
                null, bd.toAuditJson(), "Ghi nhận biến động " + formatLoaiBienDong(loai) + " (nhân khẩu mới - UC06)"
            );

            conn.commit();
            return bienDongId;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi ghi nhận biến động nhân khẩu mới: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommitAndClose(conn);
        }
    }

    // =========================================================================
    // UC07: Tổng hợp & Xuất Báo cáo nhân khẩu (.xlsx UTF-8)
    // =========================================================================

    /**
     * Tổng hợp số liệu thống kê theo trạng thái cư trú và danh sách chi tiết nhân khẩu (UC07).
     * @param trangThaiFilter null / "ALL" = tất cả; "DANG_CU_TRU" = trừ KHONG_CON_CU_TRU;
     *                        hoặc 1 mã cụ thể (THUONG_TRU, TAM_TRU, TAM_VANG, KHONG_CON_CU_TRU).
     */
    public BaoCaoNhanKhauSummary getBaoCaoNhanKhau(String trangThaiFilter) {
        return getBaoCaoNhanKhau(trangThaiFilter, null, null);
    }

    /**
     * Tổng hợp số liệu & danh sách chi tiết báo cáo nhân khẩu (UC07) kèm lọc khoảng ngày [tuNgay, denNgay]
     * (khi nhập khoảng ngày, lọc các nhân khẩu có biến động cư trú phát sinh trong khoảng ngày đó).
     */
    public BaoCaoNhanKhauSummary getBaoCaoNhanKhau(String trangThaiFilter, LocalDate tuNgay, LocalDate denNgay) {
        requireBqtRole();
        if (tuNgay != null && denNgay != null && denNgay.isBefore(tuNgay)) {
            throw new IllegalArgumentException("Khoảng ngày không hợp lệ (Đến ngày phải lớn hơn hoặc bằng Từ ngày).");
        }

        int tongHoDangO = 0;
        int tongThuongTru = 0;
        int tongTamTru = 0;
        int tongTamVang = 0;
        int tongKhongConCuTru = 0;
        List<BaoCaoNhanKhauRow> rows = new ArrayList<>();

        try (Connection conn = MysqlConnection.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM ho_khau WHERE trang_thai = 'DANG_O'");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    tongHoDangO = rs.getInt(1);
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT trang_thai, COUNT(*) AS cnt FROM nhan_khau GROUP BY trang_thai");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String st = rs.getString("trang_thai");
                    int cnt = rs.getInt("cnt");
                    if ("THUONG_TRU".equals(st)) tongThuongTru = cnt;
                    else if ("TAM_TRU".equals(st)) tongTamTru = cnt;
                    else if ("TAM_VANG".equals(st)) tongTamVang = cnt;
                    else if ("KHONG_CON_CU_TRU".equals(st)) tongKhongConCuTru = cnt;
                }
            }

            StringBuilder sql = new StringBuilder(
                    "SELECT hk.ma_can_ho, nk.ho_ten, nk.ngay_sinh, nk.gioi_tinh, nk.cccd, "
                  + "nk.quan_he_chu_ho, nk.nghe_nghiep, nk.trang_thai "
                  + "FROM nhan_khau nk "
                  + "JOIN ho_khau hk ON hk.id = nk.ho_khau_id "
                  + "WHERE 1=1"
            );
            String filter = (trangThaiFilter == null || trangThaiFilter.isBlank())
                    ? "ALL" : trangThaiFilter.trim().toUpperCase();
            String boundParam = null;

            if ("DANG_CU_TRU".equals(filter)) {
                sql.append(" AND nk.trang_thai <> 'KHONG_CON_CU_TRU'");
            } else if (!"ALL".equals(filter)) {
                if (!VALID_TRANG_THAI_NK.contains(filter)) {
                    throw new IllegalArgumentException("Trạng thái lọc báo cáo không hợp lệ: " + filter);
                }
                sql.append(" AND nk.trang_thai = ?");
                boundParam = filter;
            }
            List<Object> params = new ArrayList<>();
            if (boundParam != null) {
                params.add(boundParam);
            }
            if (tuNgay != null || denNgay != null) {
                sql.append(" AND EXISTS (SELECT 1 FROM bien_dong_nhan_khau bd WHERE bd.nhan_khau_id = nk.id");
                if (tuNgay != null) {
                    sql.append(" AND bd.tu_ngay >= ?");
                    params.add(Date.valueOf(tuNgay));
                }
                if (denNgay != null) {
                    sql.append(" AND bd.tu_ngay <= ?");
                    params.add(Date.valueOf(denNgay));
                }
                sql.append(")");
            }
            sql.append(" ORDER BY hk.ma_can_ho ASC, "
                     + "CASE WHEN nk.quan_he_chu_ho = 'Chủ hộ' THEN 0 ELSE 1 END, nk.ho_ten ASC");

            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Date ns = rs.getDate("ngay_sinh");
                        rows.add(new BaoCaoNhanKhauRow(
                                rs.getString("ma_can_ho"),
                                rs.getString("ho_ten"),
                                ns != null ? ns.toLocalDate() : null,
                                rs.getString("gioi_tinh"),
                                rs.getString("cccd"),
                                rs.getString("quan_he_chu_ho"),
                                rs.getString("nghe_nghiep"),
                                rs.getString("trang_thai")
                        ));
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi tổng hợp báo cáo nhân khẩu: " + e.getMessage(), e);
        }

        return new BaoCaoNhanKhauSummary(
                tongHoDangO, tongThuongTru, tongTamTru, tongTamVang, tongKhongConCuTru, rows
        );
    }

    /**
     * Xuất báo cáo nhân khẩu ra tệp .xlsx chuẩn UTF-8 bằng lời gọi tĩnh ExcelExporter.exportTable(...).
     * Không khai báo throws IOException theo quy tắc Pha 4.
     */
    public boolean exportBaoCaoNhanKhau(String trangThaiFilter, File outputFile) {
        return exportBaoCaoNhanKhau(trangThaiFilter, null, null, outputFile);
    }

    public boolean exportBaoCaoNhanKhau(String trangThaiFilter, LocalDate tuNgay, LocalDate denNgay, File outputFile) {
        requireBqtRole();
        if (outputFile == null) {
            return false;
        }

        BaoCaoNhanKhauSummary summary = getBaoCaoNhanKhau(trangThaiFilter, tuNgay, denNgay);
        if (summary.getDanhSachChiTiet().isEmpty()) {
            throw new IllegalStateException("Không có dữ liệu phù hợp bộ lọc để xuất báo cáo Excel.");
        }
        String filterLabel = formatFilterLabel(trangThaiFilter);
        String dateRangeLabel = "";
        if (tuNgay != null || denNgay != null) {
            dateRangeLabel = " | Biến động: "
                    + (tuNgay != null ? tuNgay.format(DATE_FMT) : "...")
                    + " → "
                    + (denNgay != null ? denNgay.format(DATE_FMT) : "...");
        }
        String title = "BÁO CÁO NHÂN KHẨU CHUNG CƯ BLUEMOON — " + filterLabel.toUpperCase()
                     + dateRangeLabel
                     + " (Ngày xuất: " + LocalDate.now().format(DATE_FMT) + ")";

        List<String> headers = Arrays.asList(
                "STT", "Mã căn hộ", "Họ và tên", "Ngày sinh", "Giới tính",
                "CCCD", "Quan hệ chủ hộ", "Nghề nghiệp", "Trạng thái cư trú"
        );

        List<List<String>> dataRows = new ArrayList<>();
        int stt = 1;
        for (BaoCaoNhanKhauRow r : summary.getDanhSachChiTiet()) {
            dataRows.add(Arrays.asList(
                    String.valueOf(stt++),
                    nullToEmpty(r.getMaCanHo()),
                    nullToEmpty(r.getHoTen()),
                    r.getNgaySinh() != null ? r.getNgaySinh().format(DATE_FMT) : "",
                    "NAM".equalsIgnoreCase(r.getGioiTinh()) ? "Nam" : ("NU".equalsIgnoreCase(r.getGioiTinh()) ? "Nữ" : ""),
                    nullToEmpty(r.getCccd()),
                    nullToEmpty(r.getQuanHeChuHo()),
                    nullToEmpty(r.getNgheNghiep()),
                    formatTrangThaiNhanKhau(r.getTrangThai())
            ));
        }

        // Dòng tổng kết ở cuối bảng báo cáo
        dataRows.add(Arrays.asList(
                "", "TỔNG HỢP",
                "Hộ đang ở: " + summary.getTongHoDangO(),
                "Thường trú: " + summary.getTongThuongTru(),
                "Tạm trú: " + summary.getTongTamTru(),
                "Tạm vắng: " + summary.getTongTamVang(),
                "Không còn cư trú: " + summary.getTongKhongConCuTru(),
                "Đang cư trú: " + summary.getTongDangCuTru(),
                "Tổng dòng: " + summary.getDanhSachChiTiet().size()
        ));

        boolean ok = ExcelExporter.exportTable(title, headers, dataRows, outputFile);
        if (ok) {
            auditLogService.log(
                SessionManager.getCurrentUserId(),
                AuditLogService.ACTION_EXPORT,
                "bao_cao_nhan_khau",
                null,
                null,
                "{\"filter\":\"" + escapeJson(filterLabel) + "\",\"rows\":" + summary.getDanhSachChiTiet().size() + "}",
                "Xuất báo cáo nhân khẩu ra tệp Excel (UC07)"
            );
        }
        return ok;
    }

    // =========================================================================
    // Helper định dạng nhãn tiếng Việt
    // =========================================================================

    public static String formatTrangThaiNhanKhau(String code) {
        if (code == null) return "";
        switch (code) {
            case "THUONG_TRU": return "Thường trú";
            case "TAM_TRU": return "Tạm trú";
            case "TAM_VANG": return "Tạm vắng";
            case "KHONG_CON_CU_TRU": return "Không còn cư trú";
            default: return code;
        }
    }

    public static String formatLoaiBienDong(String code) {
        if (code == null) return "";
        switch (code) {
            case "SINH_MOI": return "Sinh mới";
            case "CHUYEN_DEN": return "Chuyển đến";
            case "CHUYEN_DI": return "Chuyển đi";
            case "QUA_DOI": return "Qua đời";
            case "TAM_TRU": return "Tạm trú";
            case "TAM_VANG": return "Tạm vắng";
            default: return code;
        }
    }

    public static String mapLoaiBienDongToTrangThai(String loaiBienDong) {
        if (loaiBienDong == null) {
            throw new IllegalArgumentException("Loại biến động không được để trống.");
        }
        switch (loaiBienDong.trim().toUpperCase()) {
            case "SINH_MOI":
            case "CHUYEN_DEN":
                return "THUONG_TRU";
            case "TAM_TRU":
                return "TAM_TRU";
            case "TAM_VANG":
                return "TAM_VANG";
            case "CHUYEN_DI":
            case "QUA_DOI":
                return "KHONG_CON_CU_TRU";
            default:
                throw new IllegalArgumentException("Loại biến động không hợp lệ: " + loaiBienDong);
        }
    }

    private String formatFilterLabel(String filter) {
        if (filter == null || filter.isBlank() || "ALL".equalsIgnoreCase(filter)) {
            return "Tất cả nhân khẩu";
        }
        if ("DANG_CU_TRU".equalsIgnoreCase(filter)) {
            return "Đang cư trú";
        }
        return formatTrangThaiNhanKhau(filter.trim().toUpperCase());
    }

    // =========================================================================
    // Helper nội bộ JDBC / Validation
    // =========================================================================

    private void validateBienDong(BienDongNhanKhau bd) {
        if (bd == null) {
            throw new IllegalArgumentException("Dữ liệu biến động nhân khẩu không được rỗng.");
        }
        if (bd.getNhanKhauId() <= 0) {
            throw new IllegalArgumentException("Vui lòng chọn nhân khẩu.");
        }
        String loai = bd.getLoaiBienDong() != null ? bd.getLoaiBienDong().trim().toUpperCase() : "";
        if (!VALID_LOAI_BIEN_DONG.contains(loai)) {
            throw new IllegalArgumentException("Loại biến động không hợp lệ: " + bd.getLoaiBienDong());
        }
        if (!bd.isNgayHopLe()) {
            throw new IllegalArgumentException("Ngày hiệu lực không hợp lệ (Từ ngày bắt buộc và Đến ngày >= Từ ngày).");
        }
    }

    private void changeChuHoInternal(Connection conn, int hoKhauId, int newChuHoId,
                                     String relForOld, int userId) throws SQLException {
        NhanKhau newChuHo = findById(conn, newChuHoId);
        if (newChuHo == null || newChuHo.getHoKhauId() != hoKhauId || !newChuHo.isDangCuTru()) {
            throw new IllegalArgumentException("Nhân khẩu được chọn làm Chủ hộ mới không hợp lệ.");
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE nhan_khau SET quan_he_chu_ho = ? "
              + "WHERE ho_khau_id = ? AND quan_he_chu_ho = 'Chủ hộ' AND id <> ? AND trang_thai <> 'KHONG_CON_CU_TRU'")) {
            ps.setString(1, relForOld);
            ps.setInt(2, hoKhauId);
            ps.setInt(3, newChuHoId);
            ps.executeUpdate();
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE nhan_khau SET quan_he_chu_ho = 'Chủ hộ' WHERE id = ?")) {
            ps.setInt(1, newChuHoId);
            ps.executeUpdate();
        }

        syncTenChuHo(conn, hoKhauId, newChuHo.getHoTen());

        auditLogService.log(
            conn, userId, AuditLogService.ACTION_UPDATE, "ho_khau", hoKhauId,
            null,
            "{\"chu_ho_moi_id\":" + newChuHoId + ",\"ten_chu_ho\":\"" + escapeJson(newChuHo.getHoTen()) + "\"}",
            "Đổi chủ hộ và đồng bộ ho_khau.ten_chu_ho"
        );
    }

    private void ensureHoKhauActive(Connection conn, int hoKhauId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT trang_thai FROM ho_khau WHERE id = ?")) {
            ps.setInt(1, hoKhauId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Không tìm thấy hộ gia đình ID = " + hoKhauId);
                }
                if (!"DANG_O".equalsIgnoreCase(rs.getString("trang_thai"))) {
                    throw new IllegalArgumentException("Hộ gia đình này không còn ở trạng thái DANG_O.");
                }
            }
        }
    }

    private boolean isQuanHeChuHo(String quanHe) {
        return quanHe != null && "Chủ hộ".equalsIgnoreCase(quanHe.trim());
    }

    private void validateNhanKhau(NhanKhau nk) {
        if (nk == null) {
            throw new IllegalArgumentException("Dữ liệu nhân khẩu không được rỗng.");
        }
        if (nk.getHoKhauId() <= 0) {
            throw new IllegalArgumentException("Vui lòng chọn hộ gia đình.");
        }
        if (nk.getHoTen() == null || nk.getHoTen().trim().length() < 2) {
            throw new IllegalArgumentException("Họ và tên nhân khẩu phải từ 2 ký tự trở lên.");
        }
        if (nk.getNgaySinh() == null || nk.getNgaySinh().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Ngày sinh không hợp lệ (không được lớn hơn ngày hiện tại).");
        }
        if (nk.getGioiTinh() == null || (!"NAM".equals(nk.getGioiTinh()) && !"NU".equals(nk.getGioiTinh()))) {
            throw new IllegalArgumentException("Giới tính phải là NAM hoặc NU.");
        }
        if (nk.getQuanHeChuHo() == null || nk.getQuanHeChuHo().isBlank()) {
            throw new IllegalArgumentException("Quan hệ với chủ hộ không được để trống.");
        }
        String cccd = normalizeCccd(nk.getCccd());
        if (cccd != null && !cccd.matches("\\d{12}")) {
            throw new IllegalArgumentException("Số CCCD phải gồm đúng 12 chữ số (hoặc để trống với trẻ nhỏ).");
        }
        if (nk.getTrangThai() == null || nk.getTrangThai().isBlank()) {
            nk.setTrangThai("THUONG_TRU");
        } else {
            String st = nk.getTrangThai().trim().toUpperCase();
            if (!"THUONG_TRU".equals(st) && !"TAM_TRU".equals(st) && !"TAM_VANG".equals(st)) {
                throw new IllegalArgumentException(
                    "Trạng thái nhân khẩu chỉ được chọn THUONG_TRU, TAM_TRU hoặc TAM_VANG."
                );
            }
            nk.setTrangThai(st);
        }
    }

    private String normalizeCccd(String cccd) {
        if (cccd == null || cccd.isBlank()) {
            return null;
        }
        return cccd.trim();
    }

    private String normalizeBlank(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        return s.trim();
    }

    private String nullToEmpty(String s) {
        return s != null ? s : "";
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private int insertNhanKhauRow(Connection conn, NhanKhau nk, String cccd) throws SQLException {
        String sql = "INSERT INTO nhan_khau (ho_khau_id, ho_ten, ngay_sinh, gioi_tinh, cccd, "
                   + "quan_he_chu_ho, nghe_nghiep, trang_thai) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, nk.getHoKhauId());
            ps.setString(2, nk.getHoTen().trim());
            ps.setDate(3, Date.valueOf(nk.getNgaySinh()));
            ps.setString(4, nk.getGioiTinh().trim());
            if (cccd != null) {
                ps.setString(5, cccd);
            } else {
                ps.setNull(5, Types.VARCHAR);
            }
            ps.setString(6, nk.getQuanHeChuHo().trim());
            ps.setString(7, nk.getNgheNghiep() != null ? nk.getNgheNghiep().trim() : null);
            ps.setString(8, nk.getTrangThai());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Không lấy được ID nhân khẩu vừa tạo.");
                }
                return keys.getInt(1);
            }
        }
    }

    private void syncTenChuHo(Connection conn, int hoKhauId, String tenChuHo) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("UPDATE ho_khau SET ten_chu_ho = ? WHERE id = ?")) {
            ps.setString(1, tenChuHo);
            ps.setInt(2, hoKhauId);
            ps.executeUpdate();
        }
    }

    private boolean existsActiveChuHo(Connection conn, int hoKhauId, Integer excludeId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM nhan_khau WHERE ho_khau_id = ? AND quan_he_chu_ho = 'Chủ hộ' "
                   + "AND trang_thai <> 'KHONG_CON_CU_TRU'" + (excludeId != null ? " AND id <> ?" : "");
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, hoKhauId);
            if (excludeId != null) {
                ps.setInt(2, excludeId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private int countOtherActiveResidents(Connection conn, int hoKhauId, int excludeId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM nhan_khau WHERE ho_khau_id = ? AND id <> ? AND trang_thai <> 'KHONG_CON_CU_TRU'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, hoKhauId);
            ps.setInt(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private boolean hasBienDongHistory(Connection conn, int nhanKhauId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT 1 FROM bien_dong_nhan_khau WHERE nhan_khau_id = ? LIMIT 1")) {
            ps.setInt(1, nhanKhauId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private NhanKhau findById(Connection conn, int id) throws SQLException {
        String sql = "SELECT id, ho_khau_id, ho_ten, ngay_sinh, gioi_tinh, cccd, quan_he_chu_ho, "
                   + "nghe_nghiep, trang_thai, updated_at FROM nhan_khau WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapNhanKhau(rs) : null;
            }
        }
    }

    private NhanKhau findByCccd(Connection conn, String cccd) throws SQLException {
        String sql = "SELECT id, ho_khau_id, ho_ten, ngay_sinh, gioi_tinh, cccd, quan_he_chu_ho, "
                   + "nghe_nghiep, trang_thai, updated_at FROM nhan_khau WHERE cccd = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cccd);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapNhanKhau(rs) : null;
            }
        }
    }

    private NhanKhau mapNhanKhau(ResultSet rs) throws SQLException {
        NhanKhau nk = new NhanKhau();
        nk.setId(rs.getInt("id"));
        nk.setHoKhauId(rs.getInt("ho_khau_id"));
        nk.setHoTen(rs.getString("ho_ten"));
        Date ns = rs.getDate("ngay_sinh");
        nk.setNgaySinh(ns != null ? ns.toLocalDate() : null);
        nk.setGioiTinh(rs.getString("gioi_tinh"));
        nk.setCccd(rs.getString("cccd"));
        nk.setQuanHeChuHo(rs.getString("quan_he_chu_ho"));
        nk.setNgheNghiep(rs.getString("nghe_nghiep"));
        nk.setTrangThai(rs.getString("trang_thai"));
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        nk.setUpdatedAt(updatedAt != null ? updatedAt.toLocalDateTime() : null);
        return nk;
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
        }
    }

    private void restoreAutoCommitAndClose(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException ignored) {
            }
            MysqlConnection.closeConnection(conn);
        }
    }
}
