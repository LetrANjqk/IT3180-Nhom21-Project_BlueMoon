package services;

import models.KhoanThu;
import models.PhieuThu;
import models.User;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import utils.MysqlConnection;
import utils.SessionManager;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Chạy riêng bằng main. Chỉ dùng với MySQL cục bộ của dự án BlueMoon. */
public class KhoanThuTest41Den48 {
    public static void main(String[] args) throws SQLException, IOException {
        // Mỗi lần chạy dùng một tên mới. Không tái sử dụng database có sẵn.
        String db = "bm_uc10_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection setup = MysqlConnection.getConnection();
             Statement st = setup.createStatement()) {
            if (!"bluemoon_db".equals(setup.getCatalog())) {
                throw new SQLException("Hãy kiểm tra database trong db.properties.");
            }
            st.executeUpdate("CREATE DATABASE " + db);
            // Chỉ dọn database nếu chính lần chạy này đã tạo thành công.
            try {
                taoBangThu(st, db);
                for (String t : new String[]{"ky_thu", "phieu_thu", "ho_khau"}) {
                    st.executeUpdate("CREATE TABLE " + db + "." + t + " LIKE bluemoon_db." + t);
                }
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

    private static final LocalDate HOM_NAY = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
    private static final int NAM = HOM_NAY.getYear() + 1;
    private static final LocalDate HAN = LocalDate.of(NAM, 12, 25);

    private static void chayTest(String db) throws SQLException, IOException {
        User u = new User();
        u.setId(2);
        u.setTrangThai("HOAT_DONG");
        u.setRole("THANH_VIEN_BQT");
        SessionManager.setCurrentUser(u);
        try (Connection setup = ketNoiThu(db); Statement st = setup.createStatement()) {
            st.executeUpdate("ALTER TABLE ky_thu ADD FOREIGN KEY (nguoi_lap_id) REFERENCES users(id)");
            st.executeUpdate("""
                ALTER TABLE phieu_thu
                ADD FOREIGN KEY (ky_thu_id) REFERENCES ky_thu(id),
                ADD FOREIGN KEY (ho_khau_id) REFERENCES ho_khau(id),
                ADD FOREIGN KEY (khoan_thu_id) REFERENCES khoan_thu(id)
                """);
            st.executeUpdate("""
                INSERT INTO ho_khau(id,ma_can_ho,ten_chu_ho,dien_tich,ngay_lap,trang_thai) VALUES
                (1,'P1','A',65.50,'2020-01-01','DANG_O'),
                (2,'P2','B',72,'2020-01-01','DANG_O'),
                (3,'P3','C',80,'2020-01-01','NGUNG_SU_DUNG')
                """);
            st.executeUpdate("""
                INSERT INTO khoan_thu(id,ma_khoan_thu,ten_khoan_thu,loai_khoan_thu,
                    don_gia,ngay_hieu_luc,ngay_ket_thuc,trang_thai) VALUES
                (1,'PDV','Dịch vụ','BAT_BUOC',5001,'2020-01-01',NULL,'DANG_AP_DUNG'),
                (2,'PQL','Quản lý','BAT_BUOC',7000,'%1$d-11-01','%1$d-11-01','DANG_AP_DUNG'),
                (3,'Q','Quỹ','TU_NGUYEN',0,'2020-01-01',NULL,'DANG_AP_DUNG'),
                (4,'N','Ngừng','BAT_BUOC',10,'2020-01-01',NULL,'NGUNG_AP_DUNG'),
                (5,'H','Hết hạn','BAT_BUOC',10,'2020-01-01','%1$d-10-31','DANG_AP_DUNG'),
                (6,'S','Sau mốc','BAT_BUOC',10,'%1$d-11-02',NULL,'DANG_AP_DUNG')
                """.formatted(NAM));
            try (Connection c = ketNoiThu(db)) {
                int id = new KhoanThuService().lapKyThu(11, NAM, HAN, "Thử UC10", c);
                if (id <= 0) throw new AssertionError("ID kỳ không hợp lệ");
            }
            docLai(db);
            System.out.println("[PASS] TEST 41: 2 hộ x 2 khoản = 4 phiếu, 327565.50 làm tròn 327566.");
            st.executeUpdate("UPDATE ho_khau SET dien_tich=90 WHERE id=1");
            st.executeUpdate("UPDATE khoan_thu SET don_gia=6000 WHERE id=1");
            docLai(db);
            System.out.println("[PASS] TEST 42: Đổi giá và diện tích, phiếu cũ giữ nguyên.");
            loi(db,43,11,HAN,IllegalArgumentException.class,"Kỳ thu đã tồn tại");
            loi(db,44,13,HAN,IllegalArgumentException.class,"Tháng phải từ 1 đến 12");
            loi(db,45,12,HOM_NAY.minusDays(1),IllegalArgumentException.class,"Hạn nộp không hợp lệ");
            u.setRole("THU_QUY");
            loi(db,46,12,HAN,SecurityException.class,"Bạn không có quyền lập kỳ thu");
            u.setRole("THANH_VIEN_BQT");
            st.executeUpdate("UPDATE ho_khau SET trang_thai='NGUNG_SU_DUNG'");
            loi(db,47,12,HAN,IllegalStateException.class,"Không có phiếu đủ điều kiện");
            st.executeUpdate("UPDATE ho_khau SET trang_thai='DANG_O' WHERE id=1");
            st.executeUpdate("""
                CREATE TRIGGER chan_48 BEFORE INSERT ON audit_log FOR EACH ROW
                BEGIN
                    IF NEW.doi_tuong='ky_thu' AND EXISTS
                       (SELECT 1 FROM phieu_thu WHERE ky_thu_id=NEW.doi_tuong_id)
                    THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='UC10_TEST48_AUDIT';
                    END IF;
                END
                """);
            try (Connection c = ketNoiThu(db)) {
                try {
                    new KhoanThuService().lapKyThu(12,NAM,HAN,null,c);
                    throw new AssertionError("Chưa chặn log");
                } catch (SQLException e) {
                    if (!"45000".equals(e.getSQLState()) || e.getMessage()==null
                            || !e.getMessage().contains("UC10_TEST48_AUDIT")
                            || e.getSuppressed().length!=0) throw e;
                }
                kiemTra(c);
            }
            docLai(db);
            System.out.println("[PASS] TEST 48: Lỗi log, rollback kỳ và phiếu mới. Còn 1 kỳ, 4 phiếu, 1 log.");
            kiemTraThongBaoThu(db, st);
            kiemTraCanHoThieuDienTich(db, st);
            kiemTraTuSinhMa(db);
        } finally {
            SessionManager.clearSession();
        }
    }

    private static void kiemTraThongBaoThu(String db, Statement st) throws SQLException, IOException {
        KhoanThuService service = new KhoanThuService();
        Path file = Files.createTempFile("bluemoon-thong-bao-test-", ".xlsx");
        try {
            Files.writeString(file, "file cũ");
            int kyThuId;
            try (Connection c = ketNoiThu(db)) {
                kyThuId = service.getKyThuByMonth(11, NAM, c).getId();
                try {
                    service.xuatThongBaoThu(kyThuId, file.toFile(), c);
                    throw new AssertionError("Lỗi log không được báo khi xuất Excel");
                } catch (SQLException e) {
                    if (!"45000".equals(e.getSQLState())) throw e;
                }
                if (!"file cũ".equals(Files.readString(file))) {
                    throw new AssertionError("File cũ bị thay khi ghi log lỗi");
                }
                kiemTra(c);
            }
            st.executeUpdate("DROP TRIGGER chan_48");
            try (Connection c = ketNoiThu(db)) {
                List<PhieuThu> chiTiet = service.getChiTietPhieuThu(kyThuId, c);
                if (service.getAllKyThu(c).size() != 1 || chiTiet.size() != 4
                        || chiTiet.get(0).getHoKhauId() != 1
                        || chiTiet.get(0).getSoTienPhaiNop().compareTo(new BigDecimal("327566")) != 0) {
                    throw new AssertionError("Sai danh sách kỳ hoặc số tiền phiếu đã lưu");
                }
                if (!service.xuatThongBaoThu(kyThuId, file.toFile(), c)) {
                    throw new AssertionError("Không xuất được thông báo thu");
                }
            }
            try (var input = Files.newInputStream(file);
                 var workbook = new XSSFWorkbook(input)) {
                var sheet = workbook.getSheetAt(0);
                if (sheet.getLastRowNum() != 4
                        || !"Dịch vụ".equals(sheet.getRow(2).getCell(2).getStringCellValue())
                        || !"327.566".equals(sheet.getRow(3).getCell(2).getStringCellValue())
                        || !"786.066".equals(sheet.getRow(3).getCell(4).getStringCellValue())) {
                    throw new AssertionError("Sai dữ liệu Excel thông báo thu");
                }
            }
            try (PreparedStatement ps = st.getConnection().prepareStatement("""
                    SELECT COUNT(*) FROM audit_log
                    WHERE hanh_dong = 'EXPORT' AND doi_tuong = 'ky_thu' AND doi_tuong_id = ? AND user_id = 2
                    """)) {
                ps.setInt(1, kyThuId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next() || rs.getInt(1) != 1) throw new AssertionError("Sai số log EXPORT");
                }
            }
            System.out.println("[PASS] UC10: đọc kỳ/phiếu, xuất Excel từ snapshot và ghi đúng một log EXPORT.");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void kiemTraCanHoThieuDienTich(String db, Statement st) throws SQLException {
        // Mô phỏng dữ liệu cũ thiếu diện tích trong database thử.
        st.executeUpdate("ALTER TABLE ho_khau MODIFY dien_tich DECIMAL(10,2) NULL");
        st.executeUpdate("UPDATE ho_khau SET dien_tich=NULL, trang_thai='DANG_O' WHERE id=2");
        KhoanThuService service = new KhoanThuService();
        try (Connection c = ketNoiThu(db)) {
            if (!List.of("P2").equals(service.getCanHoThieuDienTich(c))) {
                throw new AssertionError("Sai danh sách căn hộ thiếu diện tích");
            }
            int kyThuId = service.lapKyThu(12, NAM, HAN, null, c);
            List<PhieuThu> phieu = service.getChiTietPhieuThu(kyThuId, c);
            if (phieu.size() != 2 || phieu.stream().anyMatch(p -> p.getHoKhauId() != 1)) {
                throw new AssertionError("Sinh phiếu sai cho các hộ có diện tích hợp lệ");
            }
        }
        try (Connection c = ketNoiThu(db)) {
            if (!service.getAllKyThu(c).stream().map(k -> k.getThang()).toList().equals(List.of(12, 11))) {
                throw new AssertionError("Danh sách kỳ thu phải sắp xếp kỳ mới nhất trước");
            }
        }
        System.out.println("[PASS] UC10: trả cảnh báo và bỏ qua căn hộ thiếu diện tích.");
    }

    private static void kiemTraTuSinhMa(String db) throws SQLException {
        KhoanThuService service = new KhoanThuService();
        KhoanThu khoanThu = new KhoanThu();
        khoanThu.setNgayHieuLuc(HOM_NAY);
        try (Connection c = ketNoiThu(db); Statement st = c.createStatement()) {
            st.executeUpdate("INSERT INTO users(id) VALUES (1)");
        }
        User thanhVien = SessionManager.getCurrentUser();
        User truongBqt = new User();
        truongBqt.setId(1);
        truongBqt.setRole("TRUONG_BQT");
        truongBqt.setTrangThai("HOAT_DONG");
        SessionManager.setCurrentUser(truongBqt);
        try {
            int batBuoc;
            khoanThu.setTenKhoanThu("Phí tự sinh mã");
            khoanThu.setDonGia(BigDecimal.TEN);
            try (Connection c = ketNoiThu(db)) {
                batBuoc = service.createKhoanThuBatBuoc(khoanThu, 1, c);
            }
            int tuNguyen;
            khoanThu.setTenKhoanThu("Đợt tự sinh mã");
            khoanThu.setDonGia(null);
            khoanThu.setMaKhoanThu(" ");
            try (Connection c = ketNoiThu(db)) {
                tuNguyen = service.createKhoanThuTuNguyen(khoanThu, 1, c);
            }
            try (Connection c = ketNoiThu(db); PreparedStatement ps = c.prepareStatement("""
                    SELECT k.ma_khoan_thu FROM khoan_thu k
                    JOIN audit_log a ON a.doi_tuong_id = k.id
                    WHERE k.id IN (?, ?) AND a.doi_tuong = 'khoan_thu' AND a.hanh_dong = 'CREATE'
                      AND a.user_id = 1
                    ORDER BY k.id
                    """)) {
                ps.setInt(1, batBuoc);
                ps.setInt(2, tuNguyen);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next() || !rs.getString(1).matches("KT-[0-9a-f]{17}")
                            || !rs.next() || !rs.getString(1).matches("TN-[0-9a-f]{17}") || rs.next()) {
                        throw new AssertionError("Sai mã tự sinh hoặc log CREATE của Trưởng BQT");
                    }
                }
            }
        } finally {
            SessionManager.setCurrentUser(thanhVien);
        }
        System.out.println("[PASS] UC08–UC09: Trưởng BQT tạo khoản thu có mã tự sinh và log CREATE.");
    }

    private static void loi(String db,int so,int thang,LocalDate han,Class<?> loai,String msg)
            throws SQLException {
        try (Connection c = ketNoiThu(db)) {
            try {
                new KhoanThuService().lapKyThu(thang,NAM,han,null,c);
                throw new AssertionError("Phải từ chối TEST " + so);
            } catch (RuntimeException e) {
                if (!loai.isInstance(e) || !msg.equals(e.getMessage()) || e.getSuppressed().length!=0)
                    throw e;
            }
            kiemTra(c);
        }
        docLai(db);
        System.out.println("[PASS] TEST " + so + ": " + msg);
    }

    private static void docLai(String db) throws SQLException {
        try (Connection c = ketNoiThu(db)) { kiemTra(c); }
    }

    private static void kiemTra(Connection c) throws SQLException {
        String sql = """
            SELECT COUNT(*) FROM phieu_thu p JOIN ky_thu k ON p.ky_thu_id=k.id
            JOIN audit_log a ON a.doi_tuong_id=k.id
            WHERE k.thang=11 AND k.nam=%d AND k.nguoi_lap_id=2 AND k.han_nop='%s'
              AND a.user_id=2 AND a.doi_tuong='ky_thu' AND a.hanh_dong='CREATE'
              AND JSON_EXTRACT(a.gia_tri_sau,'$.so_phieu')=4
              AND (SELECT COUNT(*) FROM ky_thu)=1 AND (SELECT COUNT(*) FROM phieu_thu)=4
              AND (SELECT COUNT(*) FROM audit_log)=1
              AND p.so_tien_da_nop=0 AND p.trang_thai='CHUA_NOP'
              AND ((p.ho_khau_id=1 AND p.dien_tich_ap_dung=65.50)
                OR (p.ho_khau_id=2 AND p.dien_tich_ap_dung=72))
              AND ((p.khoan_thu_id=1 AND p.don_gia_ap_dung=5001
                    AND p.so_tien_phai_nop=IF(p.ho_khau_id=1,327566,360072))
                OR (p.khoan_thu_id=2 AND p.don_gia_ap_dung=7000
                    AND p.so_tien_phai_nop=IF(p.ho_khau_id=1,458500,504000)))
            """.formatted(NAM,HAN);
        try (Statement st=c.createStatement(); ResultSet rs=st.executeQuery(sql)) {
            if (!rs.next() || rs.getInt(1)!=4) throw new AssertionError("Sai kỳ, phiếu hoặc log UC10");
        }
    }
}
