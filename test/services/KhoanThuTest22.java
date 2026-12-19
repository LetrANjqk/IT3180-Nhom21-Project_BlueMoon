package services;

import models.User;
import utils.MysqlConnection;
import utils.SessionManager;
import java.sql.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

public class KhoanThuTest22 {
    public static void main(String[] args) throws SQLException {
        String db = "bm_test22_" + UUID.randomUUID().toString().replace("-", "");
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
        LocalDate homNay = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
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
            new KhoanThuService().updateDonGia(1, new BigDecimal("6000.00"), homNay, 3, c);
        } finally {
            SessionManager.clearSession();
        }

        // Kết nối độc lập để kiểm tra dữ liệu đã commit.
        try (Connection c = mo(db); Statement st = c.createStatement()) {
            kiemTra(st, """
                SELECT COUNT(*) FROM khoan_thu WHERE id=1 AND don_gia=6000
                    AND ngay_hieu_luc='2026-01-01'
                """, "Đơn giá danh mục hoặc ngày bắt đầu sai");
            kiemTra(st, """
                SELECT COUNT(*) FROM phieu_thu WHERE id=1 AND ky_thu_id=1 AND ho_khau_id=1
                    AND khoan_thu_id=1 AND don_gia_ap_dung=5000 AND dien_tich_ap_dung=65.50
                    AND so_tien_phai_nop=327500 AND so_tien_da_nop=100000
                    AND trang_thai='NOP_MOT_PHAN'
                """, "Phiếu cũ đã bị thay đổi");
            kiemTra(st, "SELECT COUNT(*) FROM audit_log", "Cần đúng 1 log");
            kiemTra(st, """
                SELECT COUNT(*) FROM audit_log WHERE user_id=3 AND hanh_dong='UPDATE'
                    AND doi_tuong='khoan_thu' AND doi_tuong_id=1
                    AND JSON_EXTRACT(gia_tri_truoc,'$.don_gia')=5000
                    AND JSON_EXTRACT(gia_tri_sau,'$.don_gia')=6000
                """, "Log UPDATE thiếu hoặc sai");
            System.out.println("[PASS] TEST 22: PDV 5000 -> 6000, phiếu cũ 327500, còn thiếu 227500, 1 log UPDATE.");
        }
    }

    private static void kiemTra(Statement st, String sql, String loi) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            if (!rs.next() || rs.getInt(1) != 1) throw new AssertionError(loi);
        }
    }
}
