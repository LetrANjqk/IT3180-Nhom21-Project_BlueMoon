package services;

import models.NhanKhau;
import utils.MysqlConnection;
import utils.SessionManager;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Tầng nghiệp vụ Quản lý Nhân khẩu trong hộ & Đổi chủ hộ (UC05 - Release 1).
 * Sử dụng trực tiếp các helper trên model NhanKhau đã đồng bộ trên nhánh develop:
 * isChuHo(), isDangCuTru(), toAuditJson().
 */
public class NhanKhauService {
    private static final String ROLE_TRUONG_BQT = "TRUONG_BQT";
    private static final String ROLE_THANH_VIEN_BQT = "THANH_VIEN_BQT";

    private final AuditLogService auditLogService = new AuditLogService();

    private void requireBqtRole() {
        if (!SessionManager.hasRole(ROLE_TRUONG_BQT) && !SessionManager.hasRole(ROLE_THANH_VIEN_BQT)) {
            throw new SecurityException("Bạn không có quyền thực hiện thao tác quản lý Nhân khẩu.");
        }
    }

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

            // Đồng bộ họ tên chủ hộ sang bảng ho_khau trong cùng Transaction (dùng before.getHoKhauId())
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
            "Đổi chủ hộ và đồng bộ ho_khau.ten_chu_ho (UC05)"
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


    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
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
