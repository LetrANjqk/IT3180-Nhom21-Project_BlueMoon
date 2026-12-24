package services;

import models.AuditLog;
import utils.MysqlConnection;
import utils.SessionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class AuditLogService {
    public static final String ACTION_CREATE      = "CREATE";
    public static final String ACTION_UPDATE      = "UPDATE";
    public static final String ACTION_DELETE      = "DELETE";
    public static final String ACTION_CANCEL      = "CANCEL";
    public static final String ACTION_EXPORT      = "EXPORT";
    public static final String ACTION_ROLE_CHANGE = "ROLE_CHANGE";

    public void log(int userId, String hanhDong, String doiTuong, Integer doiTuongId,
                    String giaTriTruoc, String giaTriSau, String lyDo) {
        try (Connection conn = MysqlConnection.getConnection()) {
            log(conn, userId, hanhDong, doiTuong, doiTuongId, giaTriTruoc, giaTriSau, lyDo);
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi ghi Audit Log: " + e.getMessage(), e);
        }
    }

    public void log(Connection conn, int userId, String hanhDong, String doiTuong, Integer doiTuongId,
                    String giaTriTruoc, String giaTriSau, String lyDo) throws SQLException {
        String sql = "INSERT INTO audit_log (user_id, hanh_dong, doi_tuong, doi_tuong_id, "
                   + "gia_tri_truoc, gia_tri_sau, ly_do) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, hanhDong);
            ps.setString(3, doiTuong);
            if (doiTuongId != null) {
                ps.setInt(4, doiTuongId);
            } else {
                ps.setNull(4, Types.INTEGER);
            }
            ps.setString(5, giaTriTruoc);
            ps.setString(6, giaTriSau);
            ps.setString(7, lyDo);
            ps.executeUpdate();
        }
    }

    public List<AuditLog> getLogs(Integer userId, String hanhDong, LocalDate tuNgay, LocalDate denNgay) {
        if (SessionManager.getCurrentUser() == null
                || !SessionManager.hasRole(AuthService.ROLE_TRUONG_BQT)) {
            throw new SecurityException("Chỉ vai trò Trưởng BQT (TRUONG_BQT) mới có quyền xem nhật ký thao tác hệ thống.");
        }
        if (tuNgay != null && denNgay != null && denNgay.isBefore(tuNgay)) {
            throw new IllegalArgumentException("Khoảng ngày không hợp lệ (Đến ngày phải lớn hơn hoặc bằng Từ ngày).");
        }

        StringBuilder sql = new StringBuilder(
            "SELECT id, user_id, hanh_dong, doi_tuong, doi_tuong_id, "
          + "gia_tri_truoc, gia_tri_sau, ly_do, thoi_gian FROM audit_log WHERE 1=1"
        );
        List<Object> params = new ArrayList<>();
        if (userId != null) {
            sql.append(" AND user_id = ?");
            params.add(userId);
        }
        if (hanhDong != null && !hanhDong.isBlank() && !"ALL".equalsIgnoreCase(hanhDong.trim())) {
            sql.append(" AND hanh_dong = ?");
            params.add(hanhDong.trim().toUpperCase());
        }
        if (tuNgay != null) {
            sql.append(" AND thoi_gian >= ?");
            params.add(Timestamp.valueOf(tuNgay.atStartOfDay()));
        }
        if (denNgay != null) {
            sql.append(" AND thoi_gian < ?");
            params.add(Timestamp.valueOf(denNgay.plusDays(1).atStartOfDay()));
        }
        sql.append(" ORDER BY thoi_gian DESC, id DESC");

        List<AuditLog> result = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    AuditLog item = new AuditLog();
                    item.setId(rs.getLong("id"));
                    item.setUserId(rs.getInt("user_id"));
                    item.setHanhDong(rs.getString("hanh_dong"));
                    item.setDoiTuong(rs.getString("doi_tuong"));
                    int objId = rs.getInt("doi_tuong_id");
                    item.setDoiTuongId(rs.wasNull() ? null : objId);
                    item.setGiaTriTruoc(rs.getString("gia_tri_truoc"));
                    item.setGiaTriSau(rs.getString("gia_tri_sau"));
                    item.setLyDo(rs.getString("ly_do"));
                    Timestamp ts = rs.getTimestamp("thoi_gian");
                    item.setThoiGian(ts != null ? ts.toLocalDateTime() : null);
                    result.add(item);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi truy vấn Audit Log: " + e.getMessage(), e);
        }
        return result;
    }
}