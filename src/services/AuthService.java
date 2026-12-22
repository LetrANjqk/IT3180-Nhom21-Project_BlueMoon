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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Service xử lý xác thực, hồ sơ cá nhân, đổi mật khẩu (E1: UC01-UC03)
 * và quản trị tài khoản, phê duyệt, phân quyền, khóa/mở khóa (E8: UC15a).
 */
public class AuthService {

    public static final String ROLE_TRUONG_BQT = "TRUONG_BQT";
    public static final String ROLE_THANH_VIEN_BQT = "THANH_VIEN_BQT";
    public static final String ROLE_THU_QUY = "THU_QUY";

    public static final String STATUS_CHO_DUYET = "CHO_DUYET";
    public static final String STATUS_HOAT_DONG = "HOAT_DONG";
    public static final String STATUS_BI_KHOA = "BI_KHOA";

    private static final Set<String> VALID_ROLES = Set.of(
            ROLE_TRUONG_BQT, ROLE_THANH_VIEN_BQT, ROLE_THU_QUY
    );
    private static final Set<String> VALID_STATUSES = Set.of(
            STATUS_CHO_DUYET, STATUS_HOAT_DONG, STATUS_BI_KHOA
    );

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

    // ==================== UC01 - UC03 (E1) ====================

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
                    AuditLogService.ACTION_CREATE,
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

    public void dangXuat() {
        SessionManager.clearSession();
    }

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
                    AuditLogService.ACTION_UPDATE,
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
                    AuditLogService.ACTION_UPDATE,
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

    // ==================== UC15a - QUẢN TRỊ TÀI KHOẢN (E8) ====================

    /**
     * Lấy danh sách tài khoản theo bộ lọc từ khóa, vai trò và trạng thái (chỉ TRUONG_BQT).
     */
    public List<User> getAllUsers(String keyword, String roleFilter, String statusFilter) {
        requireTruongBqt();

        StringBuilder sql = new StringBuilder(SQL_SELECT_USER_BASE + "WHERE 1=1");
        List<Object> params = new ArrayList<>();

        String cleanKeyword = trimToNull(keyword);
        if (cleanKeyword != null) {
            sql.append(" AND (username LIKE ? OR ho_ten LIKE ? OR email LIKE ?)");
            String like = "%" + cleanKeyword + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (roleFilter != null && !roleFilter.isBlank() && !"ALL".equalsIgnoreCase(roleFilter.trim())) {
            String normalizedRole = roleFilter.trim().toUpperCase();
            if (!VALID_ROLES.contains(normalizedRole)) {
                throw new IllegalArgumentException("Vai trò lọc không hợp lệ: " + roleFilter);
            }
            sql.append(" AND role = ?");
            params.add(normalizedRole);
        }
        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter.trim())) {
            String normalizedStatus = statusFilter.trim().toUpperCase();
            if (!VALID_STATUSES.contains(normalizedStatus)) {
                throw new IllegalArgumentException("Trạng thái lọc không hợp lệ: " + statusFilter);
            }
            sql.append(" AND trang_thai = ?");
            params.add(normalizedStatus);
        }
        sql.append(" ORDER BY CASE trang_thai WHEN 'CHO_DUYET' THEN 0 WHEN 'HOAT_DONG' THEN 1 ELSE 2 END, id ASC");

        List<User> list = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRowToUser(rs, false));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi tải danh sách tài khoản: " + e.getMessage(), e);
        }
        return list;
    }

    /**
     * Phê duyệt tài khoản đang ở trạng thái CHO_DUYET -> HOAT_DONG trong 1 Transaction.
     */
    public User approveUser(int targetUserId) {
        int adminId = requireTruongBqt();

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            User existing = findByIdForUpdate(conn, targetUserId, false);
            if (existing == null) {
                throw new IllegalArgumentException("Không tìm thấy tài khoản ID = " + targetUserId);
            }
            if (!STATUS_CHO_DUYET.equalsIgnoreCase(existing.getTrangThai())) {
                throw new IllegalStateException("Chỉ có thể phê duyệt tài khoản đang ở trạng thái CHỜ DUYỆT.");
            }
            String beforeJson = toUserAuditJson(existing);

            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE users SET trang_thai = ? WHERE id = ?")) {
                ps.setString(1, STATUS_HOAT_DONG);
                ps.setInt(2, targetUserId);
                ps.executeUpdate();
            }

            User updated = findById(conn, targetUserId, false);
            auditLogService.log(
                    conn,
                    adminId,
                    AuditLogService.ACTION_UPDATE,
                    TARGET_USERS,
                    targetUserId,
                    beforeJson,
                    toUserAuditJson(updated),
                    "Phê duyệt kích hoạt tài khoản chờ duyệt (UC15a)"
            );

            conn.commit();
            return updated;
        } catch (IllegalArgumentException | IllegalStateException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi phê duyệt tài khoản: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            resetAutoCommitAndClose(conn);
        }
    }

    /**
     * Khóa tài khoản HOAT_DONG -> BI_KHOA.
     * Chặn tự khóa tài khoản đang đăng nhập và chặn khóa Trưởng BQT duy nhất đang hoạt động.
     */
    public User lockUser(int targetUserId, String lyDo) {
        int adminId = requireTruongBqt();
        if (targetUserId == adminId) {
            throw new IllegalStateException("Không thể tự khóa tài khoản Trưởng BQT đang đăng nhập.");
        }
        String cleanReason = trimToNull(lyDo);
        if (cleanReason == null) {
            cleanReason = "Khóa tài khoản bởi Trưởng BQT (UC15a)";
        }

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            User existing = findByIdForUpdate(conn, targetUserId, false);
            if (existing == null) {
                throw new IllegalArgumentException("Không tìm thấy tài khoản ID = " + targetUserId);
            }
            if (STATUS_CHO_DUYET.equalsIgnoreCase(existing.getTrangThai())) {
                throw new IllegalStateException("Tài khoản đang chờ duyệt, không thể chuyển sang trạng thái khóa.");
            }
            if (STATUS_BI_KHOA.equalsIgnoreCase(existing.getTrangThai())) {
                throw new IllegalStateException("Tài khoản này đã ở trạng thái BỊ KHÓA.");
            }
            if (ROLE_TRUONG_BQT.equalsIgnoreCase(existing.getRole())
                    && countOtherActiveTruongBqt(conn, targetUserId) == 0) {
                throw new IllegalStateException("Không thể khóa tài khoản Trưởng BQT duy nhất đang hoạt động.");
            }

            String beforeJson = toUserAuditJson(existing);
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE users SET trang_thai = ? WHERE id = ?")) {
                ps.setString(1, STATUS_BI_KHOA);
                ps.setInt(2, targetUserId);
                ps.executeUpdate();
            }

            User updated = findById(conn, targetUserId, false);
            auditLogService.log(
                    conn,
                    adminId,
                    AuditLogService.ACTION_UPDATE,
                    TARGET_USERS,
                    targetUserId,
                    beforeJson,
                    toUserAuditJson(updated),
                    cleanReason
            );

            conn.commit();
            return updated;
        } catch (IllegalArgumentException | IllegalStateException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi khóa tài khoản: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            resetAutoCommitAndClose(conn);
        }
    }

    /**
     * Mở khóa tài khoản BI_KHOA -> HOAT_DONG.
     */
    public User unlockUser(int targetUserId, String lyDo) {
        int adminId = requireTruongBqt();
        String cleanReason = trimToNull(lyDo);
        if (cleanReason == null) {
            cleanReason = "Mở khóa tài khoản bởi Trưởng BQT (UC15a)";
        }

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            User existing = findByIdForUpdate(conn, targetUserId, false);
            if (existing == null) {
                throw new IllegalArgumentException("Không tìm thấy tài khoản ID = " + targetUserId);
            }
            if (!STATUS_BI_KHOA.equalsIgnoreCase(existing.getTrangThai())) {
                throw new IllegalStateException("Chỉ có thể mở khóa tài khoản đang ở trạng thái BỊ KHÓA.");
            }

            String beforeJson = toUserAuditJson(existing);
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE users SET trang_thai = ? WHERE id = ?")) {
                ps.setString(1, STATUS_HOAT_DONG);
                ps.setInt(2, targetUserId);
                ps.executeUpdate();
            }

            User updated = findById(conn, targetUserId, false);
            auditLogService.log(
                    conn,
                    adminId,
                    AuditLogService.ACTION_UPDATE,
                    TARGET_USERS,
                    targetUserId,
                    beforeJson,
                    toUserAuditJson(updated),
                    cleanReason
            );

            conn.commit();
            return updated;
        } catch (IllegalArgumentException | IllegalStateException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi mở khóa tài khoản: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            resetAutoCommitAndClose(conn);
        }
    }

    /**
     * Thay đổi vai trò (role) của tài khoản (UC15a).
     * Bắt buộc nhập lý do ghi Audit Log (ROLE_CHANGE); chặn tự hạ quyền hoặc hạ quyền Trưởng BQT duy nhất.
     */
    public User changeUserRole(int targetUserId, String newRole, String lyDo) {
        int adminId = requireTruongBqt();

        String normalizedRole = newRole != null ? newRole.trim().toUpperCase() : "";
        if (!VALID_ROLES.contains(normalizedRole)) {
            throw new IllegalArgumentException("Vai trò mới không hợp lệ: " + newRole);
        }
        String cleanReason = trimToNull(lyDo);
        if (cleanReason == null || cleanReason.length() < 3) {
            throw new IllegalArgumentException("Vui lòng nhập lý do điều chỉnh vai trò (tối thiểu 3 ký tự) để lưu Audit Log.");
        }

        Connection conn = null;
        try {
            conn = MysqlConnection.getConnection();
            conn.setAutoCommit(false);

            User existing = findByIdForUpdate(conn, targetUserId, false);
            if (existing == null) {
                throw new IllegalArgumentException("Không tìm thấy tài khoản ID = " + targetUserId);
            }
            if (normalizedRole.equalsIgnoreCase(existing.getRole())) {
                throw new IllegalArgumentException("Vai trò mới trùng với vai trò hiện tại của tài khoản.");
            }

            boolean demotingTruongBqt = ROLE_TRUONG_BQT.equalsIgnoreCase(existing.getRole())
                    && !ROLE_TRUONG_BQT.equalsIgnoreCase(normalizedRole);
            if (demotingTruongBqt) {
                if (targetUserId == adminId) {
                    throw new IllegalStateException("Không thể tự hạ quyền tài khoản Trưởng BQT đang đăng nhập.");
                }
                if (STATUS_HOAT_DONG.equalsIgnoreCase(existing.getTrangThai())
                        && countOtherActiveTruongBqt(conn, targetUserId) == 0) {
                    throw new IllegalStateException("Hệ thống phải duy trì ít nhất một tài khoản Trưởng BQT đang hoạt động.");
                }
            }

            String beforeJson = toUserAuditJson(existing);
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE users SET role = ? WHERE id = ?")) {
                ps.setString(1, normalizedRole);
                ps.setInt(2, targetUserId);
                ps.executeUpdate();
            }

            User updated = findById(conn, targetUserId, false);
            auditLogService.log(
                    conn,
                    adminId,
                    AuditLogService.ACTION_ROLE_CHANGE,
                    TARGET_USERS,
                    targetUserId,
                    beforeJson,
                    toUserAuditJson(updated),
                    cleanReason
            );

            conn.commit();
            return updated;
        } catch (IllegalArgumentException | IllegalStateException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Lỗi thay đổi vai trò tài khoản: " + e.getMessage(), e);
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

    private int requireTruongBqt() {
        int userId = requireAuthenticatedUserId();
        if (!SessionManager.hasRole(ROLE_TRUONG_BQT)) {
            throw new SecurityException("Chỉ vai trò Trưởng BQT (TRUONG_BQT) mới có quyền thực hiện chức năng quản trị tài khoản.");
        }
        return userId;
    }

    private int countOtherActiveTruongBqt(Connection conn, int excludeUserId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM users WHERE role = ? AND trang_thai = ? AND id <> ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ROLE_TRUONG_BQT);
            ps.setString(2, STATUS_HOAT_DONG);
            ps.setInt(3, excludeUserId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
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