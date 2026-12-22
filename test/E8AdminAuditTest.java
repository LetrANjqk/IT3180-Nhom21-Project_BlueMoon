import models.AuditLog;
import models.User;
import services.AuditLogService;
import services.AuthService;
import utils.MysqlConnection;
import utils.SessionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class E8AdminAuditTest {
    private static int pass = 0;
    private static int total = 0;

    public static void main(String[] args) {
        AuthService authService = new AuthService();
        AuditLogService auditLogService = new AuditLogService();

        int maxAuditLogIdBefore = getMaxAuditLogId();
        Integer tempUserId = null;
        String tempUsername = "e8_test_" + (System.currentTimeMillis() % 100000);

        try {
            // T1: Chặn chưa đăng nhập ở cả AuthService (UC15a) và AuditLogService (UC15b)
            SessionManager.clearSession();
            assertThrows("E8-01a: Chặn getAllUsers khi chưa đăng nhập",
                    SecurityException.class, () -> authService.getAllUsers(null, "ALL", "ALL"));
            assertThrows("E8-01b: Chặn getLogs khi chưa đăng nhập",
                    SecurityException.class, () -> auditLogService.getLogs(null, null, null, null));

            // T2: Chặn THANH_VIEN_BQT và THU_QUY ở tầng Service
            setUser(2, "bqt_member", AuthService.ROLE_THANH_VIEN_BQT);
            assertThrows("E8-02a: THANH_VIEN_BQT bị chặn getAllUsers",
                    SecurityException.class, () -> authService.getAllUsers(null, "ALL", "ALL"));
            assertThrows("E8-02b: THANH_VIEN_BQT bị chặn AuditLogService.getLogs",
                    SecurityException.class, () -> auditLogService.getLogs(null, null, null, null));

            setUser(3, "thu_quy", AuthService.ROLE_THU_QUY);
            assertThrows("E8-02c: THU_QUY bị chặn approveUser",
                    SecurityException.class, () -> authService.approveUser(4));
            assertThrows("E8-02d: THU_QUY bị chặn AuditLogService.getLogs",
                    SecurityException.class, () -> auditLogService.getLogs(null, null, null, null));

            // T3: Đăng nhập vai trò TRUONG_BQT (id=1 theo seed)
            setUser(1, "admin_bqt", AuthService.ROLE_TRUONG_BQT);
            List<User> allUsers = authService.getAllUsers(null, "ALL", "ALL");
            assertTrue("E8-03: TRUONG_BQT tải được danh sách tài khoản (>= 4 seed)", allUsers.size() >= 4);

            // T4: Chặn tự khóa và tự hạ quyền TRUONG_BQT đang đăng nhập
            assertThrows("E8-04a: Chặn tự khóa tài khoản TRUONG_BQT đang đăng nhập",
                    IllegalStateException.class, () -> authService.lockUser(1, "Test tự khóa"));
            assertThrows("E8-04b: Chặn tự hạ quyền tài khoản TRUONG_BQT đang đăng nhập",
                    IllegalStateException.class,
                    () -> authService.changeUserRole(1, AuthService.ROLE_THANH_VIEN_BQT, "Test tự hạ quyền"));

            // T5: Tạo tài khoản CHO_DUYET tạm -> approveUser -> đăng nhập thành công
            User pending = authService.dangKy(
                    "Tài Khoản Test E8", tempUsername, "TestE8@123", "TestE8@123",
                    "0912999888", "e8test@bluemoon.vn", "Thành viên thử nghiệm"
            );
            tempUserId = pending.getId();
            final int uid = tempUserId;
            assertThrows("E8-05a: Không thể khóa tài khoản đang CHO_DUYET",
                    IllegalStateException.class, () -> authService.lockUser(uid, "Test khóa chờ duyệt"));

            User approved = authService.approveUser(tempUserId);
            assertTrue("E8-05b: approveUser chuyển CHO_DUYET -> HOAT_DONG",
                    AuthService.STATUS_HOAT_DONG.equals(approved.getTrangThai()));

            User loggedInTemp = authService.dangNhap(tempUsername, "TestE8@123");
            assertTrue("E8-05c: Tài khoản sau khi duyệt đăng nhập thành công",
                    loggedInTemp != null && loggedInTemp.getId() == tempUserId);

            // Quay lại phiên TRUONG_BQT
            setUser(1, "admin_bqt", AuthService.ROLE_TRUONG_BQT);

            // T6: Đổi vai trò (bắt buộc lý do, chặn trùng vai trò, ghi Audit Log ROLE_CHANGE)
            assertThrows("E8-06a: changeUserRole từ chối khi thiếu lý do",
                    IllegalArgumentException.class,
                    () -> authService.changeUserRole(uid, AuthService.ROLE_THU_QUY, "  "));
            assertThrows("E8-06b: changeUserRole từ chối khi trùng vai trò hiện tại",
                    IllegalArgumentException.class,
                    () -> authService.changeUserRole(uid, AuthService.ROLE_THANH_VIEN_BQT, "Đổi trùng role"));

            User roleChanged = authService.changeUserRole(uid, AuthService.ROLE_THU_QUY, "Phân công kiêm nhiệm thủ quỹ test E8");
            assertTrue("E8-06c: changeUserRole cập nhật role -> THU_QUY",
                    AuthService.ROLE_THU_QUY.equals(roleChanged.getRole()));

            // T7: Khóa tài khoản (chặn đăng nhập) -> Mở khóa (đăng nhập lại được)
            User locked = authService.lockUser(uid, "Tạm khóa kiểm thử E8");
            assertTrue("E8-07a: lockUser chuyển HOAT_DONG -> BI_KHOA",
                    AuthService.STATUS_BI_KHOA.equals(locked.getTrangThai()));
            assertThrows("E8-07b: Tài khoản BI_KHOA bị chặn đăng nhập",
                    IllegalStateException.class, () -> authService.dangNhap(tempUsername, "TestE8@123"));

            setUser(1, "admin_bqt", AuthService.ROLE_TRUONG_BQT);
            User unlocked = authService.unlockUser(uid, "Mở khóa kiểm thử E8");
            assertTrue("E8-07c: unlockUser chuyển BI_KHOA -> HOAT_DONG",
                    AuthService.STATUS_HOAT_DONG.equals(unlocked.getTrangThai()));

            // T8: AuditLogService.getLogs chặn ngày ngược và đọc đúng bản ghi ROLE_CHANGE vừa tạo
            assertThrows("E8-08a: AuditLogService.getLogs chặn denNgay < tuNgay",
                    IllegalArgumentException.class,
                    () -> auditLogService.getLogs(null, null, LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 10)));

            LocalDate today = LocalDate.now();
            List<AuditLog> roleLogs = auditLogService.getLogs(1, AuditLogService.ACTION_ROLE_CHANGE, today, today);
            boolean foundRoleLog = roleLogs.stream()
                    .anyMatch(l -> "users".equals(l.getDoiTuong()) && Integer.valueOf(uid).equals(l.getDoiTuongId()));
            assertTrue("E8-08b: Truy vấn AuditLogService.getLogs tìm thấy log ROLE_CHANGE vừa ghi", foundRoleLog);
        } catch (Exception e) {
            total++;
            System.out.println("[FAIL] Lỗi ngoài dự kiến: " + e.getMessage());
            e.printStackTrace();
        } finally {
            SessionManager.clearSession();
            cleanup(tempUserId, maxAuditLogIdBefore);
        }

        System.out.println("=== KẾT QUẢ E8 TEST: " + pass + "/" + total + " [PASS] ===");
        if (pass != total) {
            System.exit(1);
        }
    }

    private static void setUser(int id, String username, String role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setRole(role);
        SessionManager.setCurrentUser(u);
    }

    private static int getMaxAuditLogId() {
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COALESCE(MAX(id), 0) FROM audit_log");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            return 0;
        }
    }

    private static void cleanup(Integer tempUserId, int maxAuditLogIdBefore) {
        try (Connection conn = MysqlConnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM audit_log WHERE id > ?")) {
                ps.setInt(1, maxAuditLogIdBefore);
                ps.executeUpdate();
            }
            if (tempUserId != null) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE id = ?")) {
                    ps.setInt(1, tempUserId);
                    ps.executeUpdate();
                }
            }
            conn.commit();
        } catch (SQLException e) {
            System.out.println("[WARN] Dọn dữ liệu test E8 gặp lỗi: " + e.getMessage());
        }
    }

    private static void assertTrue(String label, boolean cond) {
        total++;
        if (cond) {
            pass++;
            System.out.println("[PASS] " + label);
        } else {
            System.out.println("[FAIL] " + label);
        }
    }

    private static void assertThrows(String label, Class<? extends Throwable> expected, Runnable action) {
        total++;
        try {
            action.run();
            System.out.println("[FAIL] " + label + " (không ném " + expected.getSimpleName() + ")");
        } catch (Throwable ex) {
            if (expected.isInstance(ex)) {
                pass++;
                System.out.println("[PASS] " + label);
            } else {
                System.out.println("[FAIL] " + label + " (nhận " + ex.getClass().getSimpleName() + ": " + ex.getMessage() + ")");
            }
        }
    }
}