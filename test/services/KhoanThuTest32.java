package services;

import models.User;
import utils.MysqlConnection;
import utils.SessionManager;
import java.sql.*;
import java.util.UUID;

public class KhoanThuTest32 {
    public static void main(String[] args) throws SQLException {
        String db = "bm_test32_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection setup = MysqlConnection.getConnection();
             Statement st = setup.createStatement()) {
            if (!"bluemoon_db".equals(setup.getCatalog())) throw new SQLException("Sai database nguồn");
            st.executeUpdate("CREATE DATABASE " + db);
            try {
                for (String bang : new String[]{"khoan_thu", "phieu_thu", "audit_log"}) {
                    st.executeUpdate("CREATE TABLE " + db + "." + bang + " LIKE bluemoon_db." + bang);
                }
                // LIKE không sao chép khóa ngoại. Dùng hộ và kỳ giả lập, tạo lại FK của log.
                st.executeUpdate("CREATE TABLE " + db + ".users (id INT PRIMARY KEY) ENGINE=InnoDB");
                st.executeUpdate("INSERT INTO " + db + ".users VALUES (3)");
                st.executeUpdate("ALTER TABLE " + db + ".audit_log ADD FOREIGN KEY (user_id) REFERENCES "
                        + db + ".users(id)");
                chayTest(db);

            } finally {
                st.executeUpdate("DROP DATABASE " + db);
                System.out.println("Đã dọn database thử " + db);
            }
        }
    }

    private static Connection mo(String db) throws SQLException {
        Connection c = MysqlConnection.getConnection();
        try {
            c.setCatalog(db);
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT DATABASE()")) {
                if (!rs.next() || !db.equals(rs.getString(1))) throw new SQLException("Sai database thử");
            }
            return c;
        } catch (SQLException e) {
            c.close();
            throw e;
        }
    }

    private static void chayTest(String db) throws SQLException {
        User u = new User();
        u.setId(3);
        u.setRole("THANH_VIEN_BQT");
        u.setTrangThai("HOAT_DONG");
        SessionManager.setCurrentUser(u);
        try (Connection c = mo(db); Statement st = c.createStatement()) {
            st.executeUpdate("""
                INSERT INTO khoan_thu(id,ma_khoan_thu,ten_khoan_thu,loai_khoan_thu,
                                     don_gia,ngay_hieu_luc,trang_thai)
                VALUES (1,'PDV','Phí dịch vụ thử','BAT_BUOC',5000,'2026-01-01','DANG_AP_DUNG')
                """);
            st.executeUpdate("""
                INSERT INTO phieu_thu(id,ky_thu_id,ho_khau_id,khoan_thu_id,don_gia_ap_dung,
                                      dien_tich_ap_dung,so_tien_phai_nop,so_tien_da_nop,trang_thai)
                VALUES (1,1,1,1,5000,65.50,327500,100000,'NOP_MOT_PHAN')
                """);


            // Chỉ chặn log nếu thao tác ngừng đã thực sự diễn ra trong giao dịch.
            st.executeUpdate("""
                CREATE TRIGGER chan_log_32 BEFORE INSERT ON audit_log
                FOR EACH ROW BEGIN
                    IF NEW.hanh_dong='UPDATE' AND NEW.doi_tuong='khoan_thu'
                       AND NEW.doi_tuong_id=1 AND EXISTS
                       (SELECT 1 FROM khoan_thu WHERE id=1 AND trang_thai='NGUNG_AP_DUNG')
                    THEN
                        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='UC08_TEST32_AUDIT';
                    END IF;
                END
                """);
            try {
                new KhoanThuService().ngungApDung(1, 3, c);
                throw new AssertionError("Không gặp lỗi ghi log như dự kiến");
            } catch (SQLException e) {
                if (!"45000".equals(e.getSQLState()) || e.getMessage() == null
                        || !e.getMessage().contains("UC08_TEST32_AUDIT")
                        || e.getSuppressed().length != 0) throw e;
            }
            // Đọc ngay trên kết nối vừa ghi để phát hiện thiếu rollback.
            xacNhan(st);
        } finally {
            SessionManager.clearSession();
        }
        try (Connection c = mo(db); Statement st = c.createStatement()) {
            xacNhan(st);
        }
        System.out.println("[PASS] TEST 32: Rollback về DANG_AP_DUNG, còn thiếu 227500, 0 log.");
    }

    private static void xacNhan(Statement st) throws SQLException {
            kiemTra(st, """
                SELECT COUNT(*) FROM khoan_thu WHERE id=1 AND ma_khoan_thu='PDV'
                AND trang_thai='DANG_AP_DUNG' AND don_gia=5000
                AND ngay_hieu_luc='2026-01-01' AND ngay_ket_thuc IS NULL
                """, "Sai trạng thái hoặc thay đổi giá, ngày");
            kiemTra(st, "SELECT COUNT(*) FROM phieu_thu", "Sai số phiếu");
            kiemTra(st, """
                SELECT COUNT(*) FROM phieu_thu WHERE id=1 AND khoan_thu_id=1
                AND ky_thu_id=1 AND ho_khau_id=1 AND don_gia_ap_dung=5000
                AND dien_tich_ap_dung=65.50 AND so_tien_phai_nop=327500
                AND so_tien_da_nop=100000 AND so_tien_phai_nop-so_tien_da_nop=227500
                AND trang_thai='NOP_MOT_PHAN'
                """, "Phiếu cũ hoặc công nợ thay đổi");
            kiemTra(st, "SELECT COUNT(*)=0 FROM audit_log", "Còn log sau rollback");
    }

    private static void kiemTra(Statement st, String sql, String loi) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            if (!rs.next() || rs.getInt(1) != 1) throw new AssertionError(loi);
        }
    }
}
