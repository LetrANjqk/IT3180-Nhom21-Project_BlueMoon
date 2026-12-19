package services;

import models.KhoanThu;
import models.User;
import utils.MysqlConnection;
import utils.SessionManager;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.UUID;

/** Chạy riêng bằng main. Chỉ dùng với MySQL cục bộ của dự án BlueMoon. */
public class KhoanThuTest18Den21 {
    public static void main(String[] args) throws SQLException {
        // Mỗi lần chạy dùng một tên mới. Không tái sử dụng database có sẵn.
        String db = "bm_uc08_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection setup = MysqlConnection.getConnection();
             Statement st = setup.createStatement()) {
            if (!"bluemoon_db".equals(setup.getCatalog())) {
                throw new SQLException("Hãy kiểm tra database trong db.properties.");
            }
            st.executeUpdate("CREATE DATABASE " + db);
            // Chỉ dọn database nếu chính lần chạy này đã tạo thành công.
            try {
                taoBangThu(st, db);
                chayTest(db);
            } finally {
                st.executeUpdate("DROP DATABASE " + db);
                System.out.println("Đã dọn database thử " + db);
            }
        }
    }

    private static void taoBangThu(Statement st, String db) throws SQLException {
        // Chỉ sao chép cấu trúc, không lấy dữ liệu hoặc mật khẩu người dùng.
        st.executeUpdate("CREATE TABLE " + db + ".khoan_thu LIKE bluemoon_db.khoan_thu");
        st.executeUpdate("CREATE TABLE " + db + ".audit_log LIKE bluemoon_db.audit_log");
        st.executeUpdate("CREATE TABLE " + db + ".users (id INT PRIMARY KEY) ENGINE=InnoDB");
        int n = st.executeUpdate("INSERT INTO " + db + ".users(id) "
                + "SELECT id FROM bluemoon_db.users WHERE id=2 AND username='bqt_member' "
                + "AND role='THANH_VIEN_BQT' AND trang_thai='HOAT_DONG'");
        if (n != 1) throw new AssertionError("Không tìm thấy Thành viên BQT hoạt động có ID 2.");

        // CREATE TABLE ... LIKE không sao chép khóa ngoại.
        st.executeUpdate("ALTER TABLE " + db + ".audit_log ADD CONSTRAINT fk_audit_user "
                + "FOREIGN KEY (user_id) REFERENCES " + db + ".users(id) "
                + "ON DELETE RESTRICT ON UPDATE CASCADE");
    }

    private static Connection ketNoiThu(String db) throws SQLException {
        Connection conn = MysqlConnection.getConnection();
        try {
            conn.setCatalog(db);
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT DATABASE()")) {
                if (!rs.next() || !db.equals(rs.getString(1))) {
                    throw new SQLException("Chưa chuyển sang database thử. Dừng trước khi ghi.");
                }
            }
            return conn;
        } catch (SQLException e) {
            conn.close();
            throw e;
        }
    }

    private static void chayTest(String db) throws SQLException {
        KhoanThuService service = new KhoanThuService();

        User user = new User();
        user.setId(2);
        user.setRole("THANH_VIEN_BQT");
        user.setUsername("bqt_member");
        user.setTrangThai("HOAT_DONG");

        KhoanThu kt = new KhoanThu();
        kt.setMaKhoanThu("PVS_TEST18");
        kt.setTenKhoanThu("Phí vệ sinh thử nghiệm");
        kt.setLoaiKhoanThu("BAT_BUOC");
        kt.setDonGia(new BigDecimal("2000.00"));
        kt.setNgayHieuLuc(LocalDate.of(2026, 12, 1));
        kt.setTrangThai("DANG_AP_DUNG");
        kt.setMoTa("Kiểm thử UC08");

        SessionManager.setCurrentUser(user);
        try {
            int id;
            try (Connection testConn = ketNoiThu(db)) {
                id = service.createKhoanThuBatBuoc(kt, user.getId(), testConn);
            }
            if (id <= 0) throw new AssertionError("ID không hợp lệ");
            // Đọc bằng kết nối khác để xác nhận dữ liệu đã được commit.
            try (Connection conn = ketNoiThu(db);
                 Statement st = conn.createStatement()) {
                try (ResultSet rs = st.executeQuery("SELECT * FROM khoan_thu")) {
                    if (!rs.next() || rs.getInt("id") != id
                            || !kt.getMaKhoanThu().equals(rs.getString("ma_khoan_thu"))
                            || !kt.getTenKhoanThu().equals(rs.getString("ten_khoan_thu"))
                            || !"BAT_BUOC".equals(rs.getString("loai_khoan_thu"))
                            || !"DANG_AP_DUNG".equals(rs.getString("trang_thai"))
                            || kt.getDonGia().compareTo(rs.getBigDecimal("don_gia")) != 0
                            || !kt.getNgayHieuLuc().equals(rs.getObject("ngay_hieu_luc", LocalDate.class))
                            || rs.getDate("ngay_ket_thuc") != null
                            || !kt.getMoTa().equals(rs.getString("mo_ta")) || rs.next()) {
                        throw new AssertionError("Cần đúng một khoản thu khớp dữ liệu nhập.");
                    }
                }
                try (ResultSet rs = st.executeQuery("SELECT * FROM audit_log")) {
                    if (!rs.next() || rs.getInt("user_id") != 2
                            || !"CREATE".equals(rs.getString("hanh_dong"))
                            || !"khoan_thu".equals(rs.getString("doi_tuong"))
                            || rs.getInt("doi_tuong_id") != id
                            || rs.getString("gia_tri_truoc") != null
                            || rs.getString("gia_tri_sau") == null
                            || !rs.getString("gia_tri_sau").contains(kt.getMaKhoanThu())
                            || rs.next()) {
                        throw new AssertionError("Cần đúng một log CREATE khớp khoản thu và người tạo.");
                    }
                }
            }
            System.out.println("[PASS] TEST 18: 1 khoản thu và 1 log CREATE, ID = " + id);

            String tenGoc = kt.getTenKhoanThu();

            // Chỉ trùng mã, tên phải khác.
            kt.setTenKhoanThu("Tên mới cho TEST 19");
            kiemTraTrung(db, service, kt, id, 19, "Mã khoản thu đã tồn tại");

            // Chỉ trùng tên, mã phải khác.
            kt.setMaKhoanThu("PVS_TEST20");
            kt.setTenKhoanThu(tenGoc);
            kiemTraTrung(db, service, kt, id, 20, "Tên khoản thu đã tồn tại");

            // Dùng dữ liệu hợp lệ và duy nhất để đi tới bước ghi nhật ký.
            kt.setMaKhoanThu("PVS_TEST21");
            kt.setTenKhoanThu("Phí vệ sinh thử rollback");
            try (Connection c = ketNoiThu(db); Statement st = c.createStatement()) {
                // Trigger chỉ tồn tại trong database thử. Chỉ báo lỗi khi đã thấy khoản thu mới.
                st.executeUpdate("""
                    CREATE TRIGGER chan_audit_21 BEFORE INSERT ON audit_log
                    FOR EACH ROW BEGIN
                        IF EXISTS (SELECT 1 FROM khoan_thu
                                   WHERE id = NEW.doi_tuong_id AND ma_khoan_thu = 'PVS_TEST21')
                        THEN
                            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'UC08_TEST21_AUDIT';
                        END IF;
                    END
                    """);
                try {
                    service.createKhoanThuBatBuoc(kt, user.getId(), c);
                    throw new AssertionError("TEST 21: Service không báo lỗi khi ghi log");
                } catch (SQLException e) {
                    if (!"45000".equals(e.getSQLState()) || e.getMessage() == null
                            || !e.getMessage().contains("UC08_TEST21_AUDIT")
                            || e.getSuppressed().length > 0) throw e;
                }
                // Kiểm tra trước khi đóng, tránh nhầm rollback tự động khi đóng kết nối.
                chiConDuLieuGoc(c, id);
            }
            try (Connection c = ketNoiThu(db)) {
                chiConDuLieuGoc(c, id);
            }
            System.out.println("[PASS] TEST 21: Lỗi ghi log, đã rollback. Còn 1 khoản thu và 1 log.");
        } finally {
            SessionManager.clearSession();
        }
    }

    private static void kiemTraTrung(String db, KhoanThuService service, KhoanThu kt,
                                     int id, int soTest, String loi) throws SQLException {
        try (Connection c = ketNoiThu(db)) {
            try {
                service.createKhoanThuBatBuoc(kt, SessionManager.getCurrentUserId(), c);
                throw new AssertionError("TEST " + soTest + ": đã chấp nhận dữ liệu trùng");
            } catch (IllegalArgumentException e) {
                if (!loi.equals(e.getMessage())) throw e;
            }
            chiConDuLieuGoc(c, id);
        }
        System.out.println("[PASS] TEST " + soTest + ": " + loi);
    }

    private static void chiConDuLieuGoc(Connection c, int id) throws SQLException {
        String sql = """
            SELECT (SELECT COUNT(*) FROM khoan_thu),
                   (SELECT COUNT(*) FROM audit_log),
                   (SELECT COUNT(*) FROM khoan_thu k JOIN audit_log a ON a.doi_tuong_id = k.id
                    WHERE k.id = ? AND k.ma_khoan_thu = 'PVS_TEST18'
                      AND a.doi_tuong = 'khoan_thu' AND a.hanh_dong = 'CREATE' AND a.user_id = 2)
            """;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) != 1 || rs.getInt(2) != 1 || rs.getInt(3) != 1) {
                    throw new AssertionError("Sau ca lỗi phải còn đúng khoản thu và log của TEST 18");
                }
            }
        }
    }

}
