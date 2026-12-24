import models.AuditLog;
import models.User;
import services.AuditLogService;
import utils.ExcelExporter;
import utils.MysqlConnection;
import utils.PasswordUtil;
import utils.SessionManager;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.List;

public class CoreSmokeTest {
    public static void main(String[] args) throws Exception {
        // ST-01: Kiểm tra kết nối MySQL & dữ liệu seed ho_khau
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM ho_khau");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            int count = rs.getInt(1);
            if (count != 12) {
                throw new AssertionError("ST-01 thất bại: kỳ vọng 12 hộ, thực tế = " + count);
            }
            System.out.println("[PASS] ST-01: Kết nối MySQL thành công (12 hộ trong ho_khau).");
        }

        // ST-02: Kiểm tra băm & đối chiếu mật khẩu BCrypt với tài khoản seed admin_bqt
        String hashFromDb;
        int adminId;
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, password_hash FROM users WHERE username = 'admin_bqt'");
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                throw new AssertionError("ST-02 thất bại: không tìm thấy admin_bqt.");
            }
            adminId = rs.getInt("id");
            hashFromDb = rs.getString("password_hash");
        }
        if (!PasswordUtil.verifyPassword("Admin@123", hashFromDb)
            || PasswordUtil.verifyPassword("SaiMatKhau", hashFromDb)) {
            throw new AssertionError("ST-02 thất bại: BCrypt verifyPassword không khớp.");
        }
        String newHash = PasswordUtil.hashPassword("Test@12345");
        if (!newHash.startsWith("$2a$10$") || !PasswordUtil.verifyPassword("Test@12345", newHash)) {
            throw new AssertionError("ST-02 thất bại: BCrypt hashPassword sai định dạng.");
        }
        System.out.println("[PASS] ST-02: PasswordUtil (BCrypt) xác thực khớp 100%.");

        // ST-03: Kiểm tra SessionManager
        User admin = new User();
        admin.setId(adminId);
        admin.setUsername("admin_bqt");
        admin.setRole("TRUONG_BQT");
        SessionManager.setCurrentUser(admin);
        if (SessionManager.getCurrentUserId() != adminId
            || !SessionManager.hasRole("TRUONG_BQT")
            || SessionManager.hasRole("THU_QUY")) {
            throw new AssertionError("ST-03 thất bại: SessionManager kiểm tra vai trò sai.");
        }
        SessionManager.clearSession();
        if (SessionManager.getCurrentUser() != null) {
            throw new AssertionError("ST-03 thất bại: clearSession không xóa phiên.");
        }
        System.out.println("[PASS] ST-03: SessionManager hoạt động chính xác.");

        // ST-04: Kiểm tra AuditLogService ghi và lọc log (sau đó dọn bản ghi test)
        AuditLogService auditService = new AuditLogService();
        auditService.log(adminId, AuditLogService.ACTION_CREATE, "test_core", null, null, "{}", "Smoke test");
        SessionManager.setCurrentUser(admin);
        List<AuditLog> logs = auditService.getLogs(adminId, AuditLogService.ACTION_CREATE, LocalDate.now(), LocalDate.now());
        SessionManager.clearSession();
        boolean found = logs.stream().anyMatch(l -> "test_core".equals(l.getDoiTuong()));
        if (!found) {
            throw new AssertionError("ST-04 thất bại: không đọc lại được bản ghi Audit Log.");
        }
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM audit_log WHERE doi_tuong = 'test_core'")) {
            ps.executeUpdate();
        }
        System.out.println("[PASS] ST-04: AuditLogService ghi, truy vấn và dọn dữ liệu test thành công.");

        // ST-05: Kiểm tra ExcelExporter xuất tiếng Việt UTF-8
        File out = new File("test_export.xlsx");
        boolean ok = ExcelExporter.exportTable(
            "DANH SÁCH KIỂM THỬ BLUEMOON",
            List.of("Mã căn hộ", "Tên chủ hộ", "Số tiền (VNĐ)"),
            List.of(List.of("P0601", "Nguyễn Văn An", "786.000")),
            out
        );
        if (!ok || !out.exists() || out.length() == 0) {
            throw new AssertionError("ST-05 thất bại: không xuất được tệp test_export.xlsx.");
        }
        out.delete();
        System.out.println("[PASS] ST-05: ExcelExporter xuất tệp .xlsx UTF-8 thành công.");
        System.out.println("=== TOÀN BỘ 5/5 CA SMOKE TEST ĐẠT ===");
    }
}