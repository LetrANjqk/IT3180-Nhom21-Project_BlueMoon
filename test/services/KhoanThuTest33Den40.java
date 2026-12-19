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
public class KhoanThuTest33Den40 {
    public static void main(String[] args) throws SQLException {
        // Mỗi lần chạy dùng một tên mới. Không tái sử dụng database có sẵn.
        String db = "bm_uc09_" + UUID.randomUUID().toString().replace("-", "");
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
        kt.setMaKhoanThu("QTN33");
        kt.setTenKhoanThu("Quỹ \"Áo ấm\"");
        kt.setNgayHieuLuc(LocalDate.of(2026, 12, 1));
        kt.setNgayKetThuc(LocalDate.of(2026, 12, 31));
        SessionManager.setCurrentUser(user);
        try {
            int id;
            try (Connection c = ketNoiThu(db)) {
                id = service.createKhoanThuTuNguyen(kt, 2, c);
            }
            docLai(db, id);
            System.out.println("[PASS] TEST 33: TU_NGUYEN, giá 0, 1 log CREATE.");
            kt.setDonGia(BigDecimal.ZERO);
            kt.setTenKhoanThu("Quỹ khác");
            tuChoi(db, kt, 34, "Mã khoản thu đã tồn tại");
            kt.setMaKhoanThu("QTN34");
            kt.setTenKhoanThu("Quỹ \"Áo ấm\"");
            tuChoi(db, kt, 35, "Tên khoản thu đã tồn tại");
            kt.setTenKhoanThu("Quỹ khác");
            kt.setDonGia(BigDecimal.TEN);
            tuChoi(db, kt, 36, "Đợt tự nguyện không áp dụng đơn giá");
            kt.setDonGia(BigDecimal.ZERO);
            kt.setNgayKetThuc(kt.getNgayHieuLuc().minusDays(1));
            tuChoi(db, kt, 37, "Ngày kết thúc không được trước ngày hiệu lực");
            kt.setNgayKetThuc(null);
            user.setTrangThai("CHO_DUYET");
            tuChoi(db, kt, 38, "Bạn không có quyền tạo khoản thu");
            user.setTrangThai("HOAT_DONG");
            user.setRole("THU_QUY");
            tuChoi(db, kt, 39, "Bạn không có quyền tạo khoản thu");
            user.setRole("THANH_VIEN_BQT");
            docLai(db, id);
            try (Connection c = ketNoiThu(db); Statement st = c.createStatement()) {
                st.executeUpdate("""
                    CREATE TRIGGER chan_40 BEFORE INSERT ON audit_log FOR EACH ROW
                    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='UC09_TEST40_AUDIT'
                    """);
                try {
                    service.createKhoanThuTuNguyen(kt, 2, c);
                    throw new AssertionError("Không gặp lỗi ghi log");
                } catch (SQLException e) {
                    if (!"45000".equals(e.getSQLState()) || e.getMessage() == null
                            || !e.getMessage().contains("UC09_TEST40_AUDIT")
                            || e.getSuppressed().length != 0) throw e;
                }
                kiemTra(c, id);
            }
            docLai(db, id);
            System.out.println("[PASS] TEST 40: Rollback, còn 1 đợt và 1 log.");
        } finally {
            SessionManager.clearSession();
        }
    }

    private static void tuChoi(String db, KhoanThu kt, int test, String loi) throws SQLException {
        try (Connection c = ketNoiThu(db)) {
            try {
                new KhoanThuService().createKhoanThuTuNguyen(kt, 2, c);
                throw new AssertionError("TEST " + test + " phải từ chối");
            } catch (IllegalArgumentException | SecurityException e) {
                if (!loi.equals(e.getMessage()) || e.getSuppressed().length != 0
                        || (test >= 38) != (e instanceof SecurityException)) throw e;
            }
        }
        System.out.println("[PASS] TEST " + test + ": " + loi);
    }

    private static void docLai(String db, int id) throws SQLException {
        try (Connection c = ketNoiThu(db)) {
            kiemTra(c, id);
        }
    }

    private static void kiemTra(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT k.ten_khoan_thu FROM khoan_thu k JOIN audit_log a ON a.doi_tuong_id=k.id
                WHERE k.id=? AND k.ma_khoan_thu='QTN33' AND k.loai_khoan_thu='TU_NGUYEN'
                  AND k.don_gia=0 AND k.trang_thai='DANG_AP_DUNG'
                  AND k.ngay_hieu_luc='2026-12-01' AND k.ngay_ket_thuc='2026-12-31'
                  AND a.user_id=2 AND a.hanh_dong='CREATE' AND a.doi_tuong='khoan_thu'
                  AND JSON_UNQUOTE(JSON_EXTRACT(a.gia_tri_sau,'$.ten_khoan_thu'))=k.ten_khoan_thu
                  AND JSON_UNQUOTE(JSON_EXTRACT(a.gia_tri_sau,'$.loai_khoan_thu'))='TU_NGUYEN'
                  AND (SELECT COUNT(*) FROM khoan_thu)=1 AND (SELECT COUNT(*) FROM audit_log)=1
                """)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || !"Quỹ \"Áo ấm\"".equals(rs.getString(1)))
                    throw new AssertionError("Sai dữ liệu đợt hoặc log CREATE");
            }
        }
    }
}
