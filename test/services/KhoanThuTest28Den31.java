package services;

import models.User;
import utils.MysqlConnection;
import utils.SessionManager;
import java.sql.*;



import java.util.UUID;

public class KhoanThuTest28Den31 {
    public static void main(String[] args) throws SQLException {
        String db = "bm_test28_31_" + UUID.randomUUID().toString().replace("-", "");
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

            new KhoanThuService().ngungApDung(1, 3, c);
            xacNhan(db);
            System.out.println("[PASS] TEST 28: Đã ngừng PDV, còn thiếu 227500, 1 log UPDATE.");
            tuChoi(db, 29, 1, "Khoản thu đã ngừng áp dụng");
            tuChoi(db, 30, 999, "Không tìm thấy khoản thu");
            u.setRole("THU_QUY");
            SessionManager.setCurrentUser(u);
            tuChoi(db, 31, 1, "Bạn không có quyền ngừng khoản thu");
        } finally {
            SessionManager.clearSession();
        }
    }

    private static void tuChoi(String db, int test, int id, String loi) throws SQLException {
        try (Connection c = mo(db)) {
            try {
                new KhoanThuService().ngungApDung(id, 3, c);
                throw new AssertionError("TEST " + test + " phải từ chối");
            } catch (IllegalArgumentException | SecurityException e) {
                if (!loi.equals(e.getMessage()) || e.getSuppressed().length != 0
                        || (test == 31) != (e instanceof SecurityException)) throw e;
            }
        }
        xacNhan(db);
        System.out.println("[PASS] TEST " + test + ": " + loi);
    }

    private static void xacNhan(String db) throws SQLException {
        try (Connection c = mo(db); Statement st = c.createStatement()) {
            kiemTra(st, """
                SELECT COUNT(*) FROM khoan_thu WHERE id=1 AND ma_khoan_thu='PDV'
                AND trang_thai='NGUNG_AP_DUNG' AND don_gia=5000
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
            kiemTra(st, "SELECT COUNT(*) FROM audit_log", "Sai số log");
            kiemTra(st, """
                SELECT COUNT(*) FROM audit_log WHERE user_id=3 AND hanh_dong='UPDATE'
                AND doi_tuong='khoan_thu' AND doi_tuong_id=1
                AND JSON_UNQUOTE(JSON_EXTRACT(gia_tri_truoc,'$.trang_thai'))='DANG_AP_DUNG'
                AND JSON_UNQUOTE(JSON_EXTRACT(gia_tri_sau,'$.trang_thai'))='NGUNG_AP_DUNG'
                """, "Sai log ngừng áp dụng");
        }
    }

    private static void kiemTra(Statement st, String sql, String loi) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            if (!rs.next() || rs.getInt(1) != 1) throw new AssertionError(loi);
        }
    }
}
