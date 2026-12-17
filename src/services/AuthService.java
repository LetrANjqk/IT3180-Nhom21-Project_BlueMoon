package services;

import models.User;
import utils.MysqlConnection;
import utils.PasswordUtil;
import utils.SessionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.regex.Pattern;

/**
 * Service xử lý xác thực, đăng ký chờ duyệt, quản lý hồ sơ cá nhân và đổi mật khẩu (Phân hệ E1: UC01-UC03).
 * Phần quản trị tài khoản (UC15a) sẽ được bổ sung ở Giai đoạn 3 (Release 2).
 */
public class AuthService {

    public static final String ROLE_TRUONG_BQT = "TRUONG_BQT";
    public static final String ROLE_THANH_VIEN_BQT = "THANH_VIEN_BQT";
    public static final String ROLE_THU_QUY = "THU_QUY";

    public static final String STATUS_CHO_DUYET = "CHO_DUYET";
    public static final String STATUS_HOAT_DONG = "HOAT_DONG";
    public static final String STATUS_BI_KHOA = "BI_KHOA";

    private static final String ACTION_CREATE = "CREATE";
    private static final String ACTION_UPDATE = "UPDATE";
    private static final String TARGET_USERS = "users";

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_.-]{4,30}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\d{10}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final String SQL_SELECT_USER_BASE =
            "SELECT id, username, password_hash, ho_ten, so_dien_thoai, email, chuc_vu, "
                    + "role, trang_thai, created_at, updated_at FROM users ";

    private final AuditLogService auditLogService;

    public AuthService() {
        this(new AuditLogService());
    }

    public AuthService(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    /**
     * UC01 - Đăng ký tài khoản mới.
     * Mặc định gán role = THANH_VIEN_BQT, trang_thai = CHO_DUYET và ghi Audit Log CREATE trong cùng Transaction.
     */
    public User dangKy(String hoTen, String username, String matKhau, String xacNhan,
                       String soDienThoai, String email, String chucVu) {
        String cleanHoTen = trimToNull(hoTen);
        String cleanUsername = trimToNull(username);
        String cleanPhone = trimToNull(soDienThoai);
        String cleanEmail = trimToNull(email);
        String cleanChucVu = trimToNull(chucVu);

        validateHoTen(cleanHoTen);
        validateUsername(cleanUsername);
        validateNewPassword(matKhau, xacNhan);
        validateOptionalPhone(cleanPhone);
        validateOptionalEmail(cleanEmail);
        if (cleanChucVu != null && cleanChucVu.length() > 100) {
            throw new IllegalArgumentException("Chức vụ trong BQT không được vượt quá 100 ký tự.");
        }

        String passwordHash = PasswordUtil.hashPassword(matKhau);
        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            if (existsByUsername(conn, cleanUsername)) {
                throw new IllegalArgumentException("Tên đăng nhập đã tồn tại.");
            }

            String insertSql = "INSERT INTO users "
                    + "(username, password_hash, ho_ten, so_dien_thoai, email, chuc_vu, role, trang_thai) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

            int generatedId;
            try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, cleanUsername);
                ps.setString(2, passwordHash);
                ps.setString(3, cleanHoTen);
                ps.setString(4, cleanPhone);
                ps.setString(5, cleanEmail);
                ps.setString(6, cleanChucVu);
                ps.setString(7, ROLE_THANH_VIEN_BQT);
                ps.setString(8, STATUS_CHO_DUYET);
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Không lấy được ID tài khoản vừa tạo.");
                    }
                    generatedId = keys.getInt(1);
                }
            }

            User createdUser = findById(conn, generatedId, false);
            if (createdUser == null) {
                throw new SQLException("Không tìm thấy tài khoản vừa tạo.");
            }

            auditLogService.log(
                    conn,
                    generatedId,
                    ACTION_CREATE,
                    TARGET_USERS,
                    generatedId,
                    null,
                    toUserAuditJson(createdUser),
                    "Đăng ký tài khoản mới chờ Trưởng BQT phê duyệt"
            );

            conn.commit();
            return createdUser;
        } catch (IllegalArgumentException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLIntegrityConstraintViolationException e) {
            rollbackQuietly(conn);
            throw new IllegalArgumentException("Tên đăng nhập đã tồn tại.", e);
        } catch (SQLException e) {
            rollbackQuietly(conn);
            if (isDuplicateKeyError(e)) {
                throw new IllegalArgumentException("Tên đăng nhập đã tồn tại.", e);
            }
            throw new RuntimeException("Lỗi hệ thống khi đăng ký tài khoản. Vui lòng thử lại sau.", e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            resetAutoCommitAndClose(conn);
        }
    }

    /**
     * UC02 - Đăng nhập hệ thống.
     * Sai username hoặc mật khẩu trả về cùng một thông báo chung; đúng mật khẩu mới kiểm tra trạng thái tài khoản.
     */
    public User dangNhap(String username, String matKhau) {
        String cleanUsername = trimToNull(username);
        if (cleanUsername == null) {
            throw new IllegalArgumentException("Vui lòng nhập tên đăng nhập.");
        }
        if (matKhau == null || matKhau.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập mật khẩu.");
        }

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            User user = findByUsername(conn, cleanUsername, true);

            if (user == null || user.getPasswordHash() == null
                    || !PasswordUtil.verifyPassword(matKhau, user.getPasswordHash())) {
                throw new IllegalArgumentException("Sai tên đăng nhập hoặc mật khẩu.");
            }

            String trangThai = user.getTrangThai();
            if (STATUS_CHO_DUYET.equalsIgnoreCase(trangThai)) {
                throw new IllegalStateException("Tài khoản đang chờ Trưởng BQT phê duyệt.");
            }
            if (STATUS_BI_KHOA.equalsIgnoreCase(trangThai)) {
                throw new IllegalStateException("Tài khoản đã bị khóa, vui lòng liên hệ Trưởng BQT.");
            }
            if (!STATUS_HOAT_DONG.equalsIgnoreCase(trangThai)) {
                throw new IllegalStateException("Tài khoản hiện không ở trạng thái hoạt động.");
            }

            user.setPasswordHash(null);
            SessionManager.setCurrentUser(user);
            return user;
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw e;
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi kết nối cơ sở dữ liệu khi đăng nhập. Vui lòng thử lại sau.", e);
        } finally {
            MysqlConnection.closeConnection(conn);
        }
    }

    /**
     * UC02 - Đăng xuất và xóa phiên làm việc hiện tại.
     */
    public void dangXuat() {
        SessionManager.clearSession();
    }

    /**
     * UC03 - Xem thông tin hồ sơ tài khoản đang đăng nhập (không trả về passwordHash).
     */
    public User xemThongTin() {
        int currentUserId = requireAuthenticatedUserId();
        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            User user = findById(conn, currentUserId, false);
            if (user == null) {
                throw new IllegalStateException("Không tìm thấy thông tin tài khoản hiện tại.");
            }
            return user;
        } catch (IllegalStateException e) {
            throw e;
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi hệ thống khi tải thông tin cá nhân.", e);
        } finally {
            MysqlConnection.closeConnection(conn);
        }
    }

    /**
     * UC03 - Cập nhật thông tin cá nhân.
     * Chỉ cho phép cập nhật 3 trường: họ tên, số điện thoại, email (Chức vụ BQT chỉ đọc).
     */
    public User capNhatThongTin(String hoTen, String soDienThoai, String email) {
        int currentUserId = requireAuthenticatedUserId();

        String cleanHoTen = trimToNull(hoTen);
        String cleanPhone = trimToNull(soDienThoai);
        String cleanEmail = trimToNull(email);

        validateHoTen(cleanHoTen);
        validateOptionalPhone(cleanPhone);
        validateOptionalEmail(cleanEmail);

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            User existingUser = findByIdForUpdate(conn, currentUserId, false);
            if (existingUser == null) {
                throw new IllegalStateException("Không tìm thấy thông tin tài khoản hiện tại.");
            }
            String beforeJson = toUserAuditJson(existingUser);

            String updateSql = "UPDATE users SET ho_ten = ?, so_dien_thoai = ?, email = ? WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setString(1, cleanHoTen);
                ps.setString(2, cleanPhone);
                ps.setString(3, cleanEmail);
                ps.setInt(4, currentUserId);
                ps.executeUpdate();
            }

            User updatedUser = findById(conn, currentUserId, false);
            if (updatedUser == null) {
                throw new SQLException("Không tải lại được hồ sơ sau khi cập nhật.");
            }

            auditLogService.log(
                    conn,
                    currentUserId,
                    ACTION_UPDATE,
                    TARGET_USERS,
                    currentUserId,
                    beforeJson,
                    toUserAuditJson(updatedUser),
                    "Cập nhật thông tin cá nhân"
            );

            conn.commit();
            SessionManager.setCurrentUser(updatedUser);
            return updatedUser;
        } catch (IllegalArgumentException | IllegalStateException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi hệ thống khi cập nhật thông tin cá nhân.", e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            resetAutoCommitAndClose(conn);
        }
    }

    /**
     * UC03 - Đổi mật khẩu tài khoản đang đăng nhập.
     * Lưu mật khẩu mới dạng BCrypt và ghi Audit Log không chứa mật khẩu/mã băm trong cùng Transaction.
     */
    public void doiMatKhau(String matKhauCu, String matKhauMoi, String xacNhan) {
        int currentUserId = requireAuthenticatedUserId();

        if (matKhauCu == null || matKhauCu.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập mật khẩu hiện tại.");
        }
        validateNewPassword(matKhauMoi, xacNhan);
        if (matKhauMoi.equals(matKhauCu)) {
            throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại.");
        }

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            User existingUser = findByIdForUpdate(conn, currentUserId, true);
            if (existingUser == null) {
                throw new IllegalStateException("Không tìm thấy thông tin tài khoản hiện tại.");
            }

            if (existingUser.getPasswordHash() == null
                    || !PasswordUtil.verifyPassword(matKhauCu, existingUser.getPasswordHash())) {
                throw new IllegalArgumentException("Mật khẩu cũ không chính xác.");
            }

            String newHash = PasswordUtil.hashPassword(matKhauMoi);
            String updateSql = "UPDATE users SET password_hash = ? WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setString(1, newHash);
                ps.setInt(2, currentUserId);
                ps.executeUpdate();
            }

            auditLogService.log(
                    conn,
                    currentUserId,
                    ACTION_UPDATE,
                    TARGET_USERS,
                    currentUserId,
                    null,
                    "{\"password_changed\":true}",
                    "Đổi mật khẩu tài khoản"
            );

            conn.commit();
        } catch (IllegalArgumentException | IllegalStateException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi hệ thống khi đổi mật khẩu.", e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            resetAutoCommitAndClose(conn);
        }
    }

    // ==================== PRIVATE HELPERS ====================

    private int requireAuthenticatedUserId() {
        if (SessionManager.getCurrentUser() == null) {
            throw new SecurityException("Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.");
        }
        return SessionManager.getCurrentUserId();
    }

    private void validateHoTen(String hoTen) {
        if (hoTen == null) {
            throw new IllegalArgumentException("Vui lòng nhập họ và tên.");
        }
        if (hoTen.length() < 2 || hoTen.length() > 100) {
            throw new IllegalArgumentException("Họ và tên phải có độ dài từ 2 đến 100 ký tự.");
        }
    }

    private void validateUsername(String username) {
        if (username == null) {
            throw new IllegalArgumentException("Vui lòng nhập tên đăng nhập.");
        }
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new IllegalArgumentException("Tên đăng nhập phải gồm 4-30 ký tự không dấu (chữ cái, chữ số, _, ., -).");
        }
    }

    private void validateNewPassword(String matKhau, String xacNhan) {
        if (matKhau == null || matKhau.length() < 8) {
            throw new IllegalArgumentException("Mật khẩu phải có ít nhất 8 ký tự.");
        }
        if (xacNhan == null || !matKhau.equals(xacNhan)) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không khớp.");
        }
    }

    private void validateOptionalPhone(String soDienThoai) {
        if (soDienThoai != null && !PHONE_PATTERN.matcher(soDienThoai).matches()) {
            throw new IllegalArgumentException("Số điện thoại phải gồm đúng 10 chữ số.");
        }
    }

    private void validateOptionalEmail(String email) {
        if (email != null && !EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException("Địa chỉ email không đúng định dạng.");
        }
    }

    private boolean existsByUsername(Connection conn, String username) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE username = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private User findByUsername(Connection conn, String username, boolean includePasswordHash) throws SQLException {
        String sql = SQL_SELECT_USER_BASE + "WHERE username = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRowToUser(rs, includePasswordHash) : null;
            }
        }
    }

    private User findById(Connection conn, int userId, boolean includePasswordHash) throws SQLException {
        String sql = SQL_SELECT_USER_BASE + "WHERE id = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRowToUser(rs, includePasswordHash) : null;
            }
        }
    }

    private User findByIdForUpdate(Connection conn, int userId, boolean includePasswordHash) throws SQLException {
        String sql = SQL_SELECT_USER_BASE + "WHERE id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRowToUser(rs, includePasswordHash) : null;
            }
        }
    }

    private User mapRowToUser(ResultSet rs, boolean includePasswordHash) throws SQLException {
        User user = new User();
        user.setId(rs.getInt("id"));
        user.setUsername(rs.getString("username"));
        user.setPasswordHash(includePasswordHash ? rs.getString("password_hash") : null);
        user.setHoTen(rs.getString("ho_ten"));
        user.setSoDienThoai(rs.getString("so_dien_thoai"));
        user.setEmail(rs.getString("email"));
        user.setChucVu(rs.getString("chuc_vu"));
        user.setRole(rs.getString("role"));
        user.setTrangThai(rs.getString("trang_thai"));

        Timestamp createdTs = rs.getTimestamp("created_at");
        user.setCreatedAt(createdTs != null ? createdTs.toLocalDateTime() : null);

        Timestamp updatedTs = rs.getTimestamp("updated_at");
        user.setUpdatedAt(updatedTs != null ? updatedTs.toLocalDateTime() : null);
        return user;
    }

    private String toUserAuditJson(User user) {
        return String.format(
                "{\"id\":%d,\"username\":%s,\"ho_ten\":%s,\"so_dien_thoai\":%s,\"email\":%s,\"chuc_vu\":%s,\"role\":%s,\"trang_thai\":%s}",
                user.getId(),
                toJsonString(user.getUsername()),
                toJsonString(user.getHoTen()),
                toJsonString(user.getSoDienThoai()),
                toJsonString(user.getEmail()),
                toJsonString(user.getChucVu()),
                toJsonString(user.getRole()),
                toJsonString(user.getTrangThai())
        );
    }

    private String toJsonString(String value) {
        if (value == null) {
            return "null";
        }
        String escaped = value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
        return "\"" + escaped + "\"";
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean isDuplicateKeyError(SQLException e) {
        return e.getErrorCode() == 1062 || "23000".equals(e.getSQLState());
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
                // Không che lấp ngoại lệ gốc của nghiệp vụ
            }
        }
    }

    private void resetAutoCommitAndClose(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException ignored) {
                // Bỏ qua khi kết nối đã đóng
            }
            MysqlConnection.closeConnection(conn);
        }
    }
}