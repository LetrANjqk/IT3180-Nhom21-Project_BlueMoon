package services;

import models.User;
import utils.MysqlConnection;
import utils.SessionManager;
import java.sql.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

public class KhoanThuTest22Den27 {
    public static void main(String[] args) throws SQLException {
        String db = "bm_test22_27_" + UUID.randomUUID().toString().replace("-", "");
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
                kiemTraNgoaiLe(db);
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
            kiemTraSauTest22(st);
            System.out.println("[PASS] TEST 22: PDV 5000 -> 6000, phiếu cũ 327500, còn thiếu 227500, 1 log UPDATE.");
        }
    }

    private static void kiemTra(Statement st, String sql, String loi) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            if (!rs.next() || rs.getInt(1) != 1) throw new AssertionError(loi);
        }
    }

    private static void kiemTraSauTest22(Statement st) throws SQLException {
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
    }

    // Sau mỗi lỗi, chỉ được còn giá đã commit ở TEST 22, phiếu cũ và đúng 1 log.
    private static void xacNhanKhongDoi(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            kiemTraSauTest22(st);
            kiemTra(st, "SELECT COUNT(*) FROM khoan_thu WHERE id=2 AND don_gia=0 "
                    + "AND loai_khoan_thu='TU_NGUYEN'", "Đã đổi nhầm giá khoản tự nguyện");
            kiemTra(st, "SELECT COUNT(*) FROM phieu_thu", "Số phiếu đã thay đổi");
        }
    }

    private static void kiemTraNgoaiLe(String db) throws SQLException {
        try (Connection c = mo(db); Statement st = c.createStatement()) {
            st.executeUpdate("""
                INSERT INTO khoan_thu(id,ma_khoan_thu,ten_khoan_thu,loai_khoan_thu,
                                      don_gia,ngay_hieu_luc,trang_thai)
                VALUES (2,'QTN','Quỹ tự nguyện thử','TU_NGUYEN',0,'2026-01-01','DANG_AP_DUNG')
                """);
        }
        User u = new User();
        u.setId(3);
        u.setRole("THANH_VIEN_BQT");
        u.setTrangThai("HOAT_DONG");
        SessionManager.setCurrentUser(u);
        try {
            tuChoi(db, 23, 1, "-1000", "ID và đơn giá phải lớn hơn 0");
            tuChoi(db, 24, 1, "0", "ID và đơn giá phải lớn hơn 0");
            tuChoi(db, 25, 1, "6000", "Đơn giá mới trùng đơn giá hiện tại");
            tuChoi(db, 26, 2, "7000", "Chỉ đổi đơn giá khoản thu bắt buộc");
            kiemTraRollback(db);
        } finally {
            SessionManager.clearSession();
        }
    }

    private static void tuChoi(String db, int soTest, int id, String gia, String loi)
            throws SQLException {
        try (Connection c = mo(db)) {
            try {
                new KhoanThuService().updateDonGia(id, new BigDecimal(gia),
                        LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")), 3, c);
                throw new AssertionError("TEST " + soTest + " đã chấp nhận giá " + gia);
            } catch (IllegalArgumentException e) {
                if (!loi.equals(e.getMessage()) || e.getSuppressed().length > 0) throw e;
            }
            xacNhanKhongDoi(c);
        }
        try (Connection docLai = mo(db)) {
            xacNhanKhongDoi(docLai);
        }
        System.out.println("[PASS] TEST " + soTest + ": " + loi);
    }

    private static void kiemTraRollback(String db) throws SQLException {
        try (Connection c = mo(db); Statement st = c.createStatement()) {
            // Chỉ báo lỗi khi UPDATE thực sự đã đổi PDV sang 7000 trong giao dịch này.
            st.executeUpdate("""
                CREATE TRIGGER chan_update_27 BEFORE INSERT ON audit_log
                FOR EACH ROW BEGIN
                    IF NEW.hanh_dong='UPDATE' AND NEW.doi_tuong='khoan_thu'
                       AND NEW.doi_tuong_id=1 AND EXISTS
                           (SELECT 1 FROM khoan_thu WHERE id=1 AND don_gia=7000)
                    THEN
                        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='UC08_TEST27_AUDIT';
                    END IF;
                END
                """);
            try {
                new KhoanThuService().updateDonGia(1, new BigDecimal("7000"),
                        LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")), 3, c);
                throw new AssertionError("TEST 27 không gặp lỗi ghi log như dự kiến");
            } catch (SQLException e) {
                if (!"45000".equals(e.getSQLState()) || e.getMessage() == null
                        || !e.getMessage().contains("UC08_TEST27_AUDIT")
                        || e.getSuppressed().length > 0) throw e;
            }
            // Kiểm tra ngay trước khi đóng để tránh nhầm với rollback do đóng kết nối.
            xacNhanKhongDoi(c);
        }
        try (Connection docLai = mo(db)) {
            xacNhanKhongDoi(docLai);
        }
        System.out.println("[PASS] TEST 27: Rollback về 6000, phiếu cũ 327500, còn 1 log UPDATE.");
    }

}
