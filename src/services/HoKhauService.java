package services;

import models.HoKhau;
import utils.MysqlConnection;
import utils.SessionManager;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Tầng nghiệp vụ Quản lý Hộ gia đình / Căn hộ (UC04 - Release 1).
 * Sử dụng trực tiếp các helper trên model HoKhau đã đồng bộ trên nhánh develop:
 * soNhanKhau, isDangO(), toAuditJson().
 */
public class HoKhauService {
    private static final String ROLE_TRUONG_BQT = "TRUONG_BQT";
    private static final String ROLE_THANH_VIEN_BQT = "THANH_VIEN_BQT";

    private final AuditLogService auditLogService = new AuditLogService();

    private void requireBqtRole() {
        if (!SessionManager.hasRole(ROLE_TRUONG_BQT) && !SessionManager.hasRole(ROLE_THANH_VIEN_BQT)) {
            throw new SecurityException("Bạn không có quyền thực hiện thao tác quản lý Hộ gia đình.");
        }
    }

    public List<HoKhau> getAllHoKhau() {
        return getAllHoKhau(null, "ALL");
    }

    public List<HoKhau> searchHoKhau(String keyword) {
        return getAllHoKhau(keyword, "ALL");
    }

    public List<HoKhau> getAllHoKhau(String keyword, String trangThai) {
        requireBqtRole();
        StringBuilder sql = new StringBuilder(
            "SELECT hk.id, hk.ma_can_ho, hk.ten_chu_ho, hk.dien_tich, hk.so_dien_thoai, "
          + "hk.ngay_lap, hk.trang_thai, hk.updated_at, "
          + "(SELECT COUNT(*) FROM nhan_khau nk "
          + " WHERE nk.ho_khau_id = hk.id AND nk.trang_thai <> 'KHONG_CON_CU_TRU') AS so_nhan_khau "
          + "FROM ho_khau hk WHERE 1=1"
        );
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (hk.ma_can_ho LIKE ? OR hk.ten_chu_ho LIKE ?)");
            String pattern = "%" + keyword.trim() + "%";
            params.add(pattern);
            params.add(pattern);
        }
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai)) {
            sql.append(" AND hk.trang_thai = ?");
            params.add(trangThai.trim());
        }
        sql.append(" ORDER BY hk.trang_thai ASC, hk.ma_can_ho ASC");

        List<HoKhau> list = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs, true));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi truy vấn danh sách hộ gia đình: " + e.getMessage(), e);
        }
        return list;
    }

    public HoKhau getHoKhauById(int id) {
        requireBqtRole();
        String sql = "SELECT hk.id, hk.ma_can_ho, hk.ten_chu_ho, hk.dien_tich, hk.so_dien_thoai, "
                   + "hk.ngay_lap, hk.trang_thai, hk.updated_at, "
                   + "(SELECT COUNT(*) FROM nhan_khau nk "
                   + " WHERE nk.ho_khau_id = hk.id AND nk.trang_thai <> 'KHONG_CON_CU_TRU') AS so_nhan_khau "
                   + "FROM ho_khau hk WHERE hk.id = ?";
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs, true);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi truy vấn hộ gia đình: " + e.getMessage(), e);
        }
        return null;
    }

    public boolean hasChuHoNhanKhau(int hoKhauId) {
        requireBqtRole();
        String sql = "SELECT COUNT(*) FROM nhan_khau "
                   + "WHERE ho_khau_id = ? AND quan_he_chu_ho = 'Chủ hộ' AND trang_thai <> 'KHONG_CON_CU_TRU'";
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, hoKhauId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi kiểm tra chủ hộ: " + e.getMessage(), e);
        }
    }

    public int countNhanKhauByHo(int hoKhauId) {
        requireBqtRole();
        String sql = "SELECT COUNT(*) FROM nhan_khau WHERE ho_khau_id = ? AND trang_thai <> 'KHONG_CON_CU_TRU'";
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, hoKhauId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi đếm nhân khẩu: " + e.getMessage(), e);
        }
    }

    public boolean isMaCanHoActive(String maCanHo, Integer excludeId) {
        requireBqtRole();
        try (Connection conn = MysqlConnection.getConnection()) {
            return existsActiveApartment(conn, maCanHo.trim(), excludeId);
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi kiểm tra mã căn hộ: " + e.getMessage(), e);
        }
    }

    public int createHoKhau(HoKhau hk) {
        requireBqtRole();
        validateHoKhau(hk);
        int userId = SessionManager.getCurrentUserId();

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            String maCanHo = hk.getMaCanHo().trim();
            if (existsActiveApartment(conn, maCanHo, null)) {
                throw new IllegalArgumentException(
                    "Mã căn hộ '" + maCanHo + "' đã có hộ đang ở (DANG_O)."
                );
            }

            String trangThai = (hk.getTrangThai() != null && !hk.getTrangThai().isBlank())
                    ? hk.getTrangThai().trim() : "DANG_O";
            String sdt = normalizePhone(hk.getSoDienThoai());

            String sql = "INSERT INTO ho_khau (ma_can_ho, ten_chu_ho, dien_tich, so_dien_thoai, ngay_lap, trang_thai) "
                       + "VALUES (?, ?, ?, ?, ?, ?)";
            int newId;
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, maCanHo);
                ps.setString(2, hk.getTenChuHo().trim());
                ps.setBigDecimal(3, hk.getDienTich());
                if (sdt != null) {
                    ps.setString(4, sdt);
                } else {
                    ps.setNull(4, Types.VARCHAR);
                }
                ps.setDate(5, Date.valueOf(hk.getNgayLap()));
                ps.setString(6, trangThai);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Không lấy được ID hộ gia đình vừa tạo.");
                    }
                    newId = keys.getInt(1);
                }
            }

            hk.setId(newId);
            hk.setMaCanHo(maCanHo);
            hk.setTenChuHo(hk.getTenChuHo().trim());
            hk.setSoDienThoai(sdt);
            hk.setTrangThai(trangThai);

            auditLogService.log(
                conn, userId, AuditLogService.ACTION_CREATE, "ho_khau", newId,
                null, hk.toAuditJson(), "Thêm hộ gia đình mới (UC04)"
            );

            conn.commit();
            return newId;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi thêm hộ gia đình: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommitAndClose(conn);
        }
    }

    public void updateHoKhau(HoKhau hk) {
        requireBqtRole();
        if (hk == null || hk.getId() <= 0) {
            throw new IllegalArgumentException("Hộ gia đình cần cập nhật không hợp lệ.");
        }
        validateHoKhau(hk);
        int userId = SessionManager.getCurrentUserId();

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            HoKhau before = findById(conn, hk.getId());
            if (before == null) {
                throw new IllegalArgumentException("Không tìm thấy hộ gia đình ID = " + hk.getId());
            }

            String maCanHo = hk.getMaCanHo().trim();
            String targetStatus = (hk.getTrangThai() != null && !hk.getTrangThai().isBlank())
                    ? hk.getTrangThai().trim() : before.getTrangThai();
            hk.setTrangThai(targetStatus);

            if (hk.isDangO() && existsActiveApartment(conn, maCanHo, hk.getId())) {
                throw new IllegalArgumentException(
                    "Mã căn hộ '" + maCanHo + "' đã có hộ khác đang ở (DANG_O)."
                );
            }

            // Nếu hộ đã có nhân khẩu Chủ hộ thì luôn đồng bộ tên chủ hộ từ bảng nhan_khau
            String syncedTenChuHo = findActiveChuHoName(conn, hk.getId());
            String finalTenChuHo = (syncedTenChuHo != null) ? syncedTenChuHo : hk.getTenChuHo().trim();
            String sdt = normalizePhone(hk.getSoDienThoai());

            String sql = "UPDATE ho_khau SET ma_can_ho = ?, ten_chu_ho = ?, dien_tich = ?, "
                       + "so_dien_thoai = ?, ngay_lap = ?, trang_thai = ? WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, maCanHo);
                ps.setString(2, finalTenChuHo);
                ps.setBigDecimal(3, hk.getDienTich());
                if (sdt != null) {
                    ps.setString(4, sdt);
                } else {
                    ps.setNull(4, Types.VARCHAR);
                }
                ps.setDate(5, Date.valueOf(hk.getNgayLap()));
                ps.setString(6, targetStatus);
                ps.setInt(7, hk.getId());
                ps.executeUpdate();
            }

            hk.setMaCanHo(maCanHo);
            hk.setTenChuHo(finalTenChuHo);
            hk.setSoDienThoai(sdt);

            auditLogService.log(
                conn, userId, AuditLogService.ACTION_UPDATE, "ho_khau", hk.getId(),
                before.toAuditJson(), hk.toAuditJson(), "Cập nhật thông tin hộ gia đình (UC04)"
            );

            conn.commit();
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi cập nhật hộ gia đình: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommitAndClose(conn);
        }
    }

    /**
     * Xóa hộ an toàn:
     * - Nếu đã phát sinh dữ liệu ở phieu_thu / nop_tien / bien_dong_nhan_khau / nhan_khau:
     *   chuyển trạng thái sang NGUNG_SU_DUNG (và nhân khẩu còn cư trú sang KHONG_CON_CU_TRU).
     * - Ngược lại (hộ nhập nhầm chưa phát sinh dữ liệu): xóa cứng.
     *
     * @return true nếu xóa cứng, false nếu chuyển sang NGUNG_SU_DUNG.
     */
    public boolean deactivateOrDeleteHoKhau(int hoKhauId, String lyDo) {
        requireBqtRole();
        int userId = SessionManager.getCurrentUserId();

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            HoKhau before = findById(conn, hoKhauId);
            if (before == null) {
                throw new IllegalArgumentException("Không tìm thấy hộ gia đình ID = " + hoKhauId);
            }

            boolean hasRelated = daPhatSinhDuLieu(conn, hoKhauId);
            if (hasRelated) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE ho_khau SET trang_thai = 'NGUNG_SU_DUNG' WHERE id = ?")) {
                    ps.setInt(1, hoKhauId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE nhan_khau SET trang_thai = 'KHONG_CON_CU_TRU' "
                      + "WHERE ho_khau_id = ? AND trang_thai <> 'KHONG_CON_CU_TRU'")) {
                    ps.setInt(1, hoKhauId);
                    ps.executeUpdate();
                }
                HoKhau after = findById(conn, hoKhauId);
                auditLogService.log(
                    conn, userId, AuditLogService.ACTION_UPDATE, "ho_khau", hoKhauId,
                    before.toAuditJson(), after.toAuditJson(),
                    (lyDo != null && !lyDo.isBlank()) ? lyDo.trim() : "Ngừng sử dụng thay cho xóa (UC04)"
                );
                conn.commit();
                return false;
            } else {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM ho_khau WHERE id = ?")) {
                    ps.setInt(1, hoKhauId);
                    ps.executeUpdate();
                }
                auditLogService.log(
                    conn, userId, AuditLogService.ACTION_DELETE, "ho_khau", hoKhauId,
                    before.toAuditJson(), null,
                    (lyDo != null && !lyDo.isBlank()) ? lyDo.trim() : "Xóa hộ gia đình chưa phát sinh dữ liệu (UC04)"
                );
                conn.commit();
                return true;
            }
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi ngừng sử dụng/xóa hộ gia đình: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommitAndClose(conn);
        }
    }

    private void validateHoKhau(HoKhau hk) {
        if (hk == null) {
            throw new IllegalArgumentException("Dữ liệu hộ gia đình không được rỗng.");
        }
        if (hk.getMaCanHo() == null || hk.getMaCanHo().isBlank()) {
            throw new IllegalArgumentException("Mã căn hộ không được để trống.");
        }
        if (hk.getMaCanHo().trim().length() > 20) {
            throw new IllegalArgumentException("Mã căn hộ không được vượt quá 20 ký tự.");
        }
        if (hk.getTenChuHo() == null || hk.getTenChuHo().isBlank()) {
            throw new IllegalArgumentException("Tên chủ hộ không được để trống.");
        }
        if (hk.getTenChuHo().trim().length() > 100) {
            throw new IllegalArgumentException("Tên chủ hộ không được vượt quá 100 ký tự.");
        }
        if (hk.getDienTich() == null || hk.getDienTich().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Diện tích căn hộ phải lớn hơn 0.");
        }
        BigDecimal normalizedArea = hk.getDienTich().stripTrailingZeros();
        if (normalizedArea.scale() > 2 || normalizedArea.compareTo(new BigDecimal("100000000")) >= 0) {
            throw new IllegalArgumentException("Diện tích căn hộ tối đa 2 chữ số thập phân và nhỏ hơn 100.000.000 m² (DECIMAL(10,2)).");
        }
        String sdt = normalizePhone(hk.getSoDienThoai());
        if (sdt != null && !sdt.matches("\\d{10}")) {
            throw new IllegalArgumentException("Số điện thoại phải gồm đúng 10 chữ số (hoặc để trống).");
        }
        if (hk.getNgayLap() == null) {
            throw new IllegalArgumentException("Ngày lập hộ không được để trống.");
        }
    }

    private String normalizePhone(String sdt) {
        if (sdt == null || sdt.isBlank()) {
            return null;
        }
        return sdt.trim();
    }

    private boolean existsActiveApartment(Connection conn, String maCanHo, Integer excludeId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM ho_khau WHERE ma_can_ho = ? AND trang_thai = 'DANG_O'"
                   + (excludeId != null ? " AND id <> ?" : "");
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maCanHo);
            if (excludeId != null) {
                ps.setInt(2, excludeId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private String findActiveChuHoName(Connection conn, int hoKhauId) throws SQLException {
        String sql = "SELECT ho_ten FROM nhan_khau "
                   + "WHERE ho_khau_id = ? AND quan_he_chu_ho = 'Chủ hộ' AND trang_thai <> 'KHONG_CON_CU_TRU' LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, hoKhauId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("ho_ten") : null;
            }
        }
    }

    private boolean daPhatSinhDuLieu(Connection conn, int hoKhauId) throws SQLException {
        return existsByHoKhau(conn, "phieu_thu", hoKhauId)
            || existsByHoKhau(conn, "nop_tien", hoKhauId)
            || existsByHoKhau(conn, "bien_dong_nhan_khau", hoKhauId)
            || existsByHoKhau(conn, "nhan_khau", hoKhauId);
    }

    private boolean existsByHoKhau(Connection conn, String table, int hoKhauId) throws SQLException {
        String sql = "SELECT 1 FROM " + table + " WHERE ho_khau_id = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, hoKhauId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private HoKhau findById(Connection conn, int id) throws SQLException {
        String sql = "SELECT id, ma_can_ho, ten_chu_ho, dien_tich, so_dien_thoai, ngay_lap, trang_thai, updated_at "
                   + "FROM ho_khau WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs, false) : null;
            }
        }
    }

    private HoKhau mapRow(ResultSet rs, boolean includeCount) throws SQLException {
        HoKhau hk = new HoKhau();
        hk.setId(rs.getInt("id"));
        hk.setMaCanHo(rs.getString("ma_can_ho"));
        hk.setTenChuHo(rs.getString("ten_chu_ho"));
        hk.setDienTich(rs.getBigDecimal("dien_tich"));
        hk.setSoDienThoai(rs.getString("so_dien_thoai"));
        Date ngayLap = rs.getDate("ngay_lap");
        hk.setNgayLap(ngayLap != null ? ngayLap.toLocalDate() : null);
        hk.setTrangThai(rs.getString("trang_thai"));
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        hk.setUpdatedAt(updatedAt != null ? updatedAt.toLocalDateTime() : null);
        if (includeCount) {
            hk.setSoNhanKhau(rs.getInt("so_nhan_khau"));
        }
        return hk;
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
