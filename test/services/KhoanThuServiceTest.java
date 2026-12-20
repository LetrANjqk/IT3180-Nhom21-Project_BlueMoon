package services;

import models.KhoanThu;
import models.KyThu;
import models.PhieuThu;
import models.User;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import utils.MysqlConnection;
import utils.SessionManager;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** Chạy main với MySQL cục bộ. Mọi thao tác ghi dùng một database thử mới. */
public class KhoanThuServiceTest {
    private static final LocalDate HOM_NAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    private static final int NAM_KY = HOM_NAY.getYear() + 1;
    private static final LocalDate HAN_NOP = LocalDate.of(NAM_KY, 12, 25);
    private final KhoanThuService service = new KhoanThuService();
    private final String database;

    private KhoanThuServiceTest(String database) {
        this.database = database;
    }

    public static void main(String[] args) throws Exception {
        String database = "bm_test_e3_" + UUID.randomUUID().toString().replace("-", "");
        KhoanThuServiceTest test = new KhoanThuServiceTest(database);
        try (Connection source = MysqlConnection.getConnection(); Statement sql = source.createStatement()) {
            check("bluemoon_db".equals(source.getCatalog()), "db.properties phải trỏ đến bluemoon_db.");
            test.kiemTraPhienVaDocDanhMuc();
            sql.executeUpdate("CREATE DATABASE " + database + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            try {
                test.taoDuLieuThu(sql);
                int batBuoc = test.kiemTraTaoBatBuoc();
                int tuNguyen = test.kiemTraTaoTuNguyen();
                test.kiemTraLapKyVaXuatExcel(batBuoc, tuNguyen);
            } finally {
                SessionManager.clearSession();
                sql.executeUpdate("DROP DATABASE " + database);
                System.out.println("Đã dọn database thử " + database);
            }
        } finally {
            SessionManager.clearSession();
        }
    }

    private void kiemTraPhienVaDocDanhMuc() throws Exception {
        SessionManager.clearSession();
        loi(IllegalStateException.class, "đăng nhập", service::getAllKhoanThu);
        loi(IllegalStateException.class, "đăng nhập", () -> service.getKhoanThuById(1));
        loi(IllegalStateException.class, "đăng nhập", () -> service.isMaKhoanThuExists("PDV"));
        loi(IllegalStateException.class, "đăng nhập", () -> service.isTenKhoanThuExists("Phí dịch vụ"));
        loi(IllegalStateException.class, "đăng nhập", () -> service.createKhoanThuBatBuoc(new KhoanThu(), 2));

        dangNhap(2, AuthService.ROLE_THANH_VIEN_BQT, AuthService.STATUS_HOAT_DONG);
        List<KhoanThu> danhMuc = service.getAllKhoanThu();
        check(!danhMuc.isEmpty(), "Cần dữ liệu seed khoản thu trong bluemoon_db.");
        KhoanThu mau = danhMuc.get(0);
        KhoanThu timThay = service.getKhoanThuById(mau.getId());
        check(timThay != null && mau.getMaKhoanThu().equals(timThay.getMaKhoanThu()), "Đọc sai khoản thu theo ID.");
        check(service.getKhoanThuById(-1) == null, "ID không tồn tại lại có kết quả.");
        check(service.isMaKhoanThuExists(mau.getMaKhoanThu()), "Không phát hiện mã đã có.");
        check(service.isTenKhoanThuExists(mau.getTenKhoanThu()), "Không phát hiện tên đã có.");
        String chuaCo = UUID.randomUUID().toString().substring(0, 18);
        check(!service.isMaKhoanThuExists(chuaCo) && !service.isTenKhoanThuExists(chuaCo), "Phát hiện nhầm dữ liệu trùng.");
        System.out.println("[PASS] Phiên đăng nhập và đọc danh mục.");
    }

    private int kiemTraTaoBatBuoc() throws Exception {
        KhoanThu hopLe = khoan("PDV", "Phí dịch vụ thử", "5001");
        service.validateKhoanThuBatBuoc(hopLe);
        for (String gia : List.of("-1", "0", "1.001")) {
            loi(IllegalArgumentException.class, "", () -> service.validateKhoanThuBatBuoc(khoan("G", "Lỗi giá", gia)));
        }
        loi(IllegalArgumentException.class, "20 ký tự",
                () -> service.validateKhoanThuBatBuoc(khoan("123456789012345678901", "Mã dài", "1")));
        KhoanThu saiNgay = khoan(null, "Ngày sai", "100");
        saiNgay.setNgayKetThuc(saiNgay.getNgayHieuLuc().minusDays(1));
        loi(IllegalArgumentException.class, "Ngày kết thúc", () -> service.validateKhoanThuBatBuoc(saiNgay));
        loi(SecurityException.class, "Thông tin người thực hiện", () -> tao(hopLe, false, 1));
        dangNhap(3, AuthService.ROLE_THU_QUY, AuthService.STATUS_HOAT_DONG);
        loi(SecurityException.class, "không có quyền", () -> tao(hopLe, false, 3));
        dangNhap(2, AuthService.ROLE_THANH_VIEN_BQT, AuthService.STATUS_HOAT_DONG);
        loi(IllegalArgumentException.class, "Tên khoản thu", () -> tao(new KhoanThu(), false, 2));

        int batBuoc = tao(hopLe, false, 2);
        check(dem("khoan_thu") == 1 && demLog("khoan_thu", batBuoc, AuditLogService.ACTION_CREATE) == 1,
                "Thiếu khoản thu hoặc log CREATE.");
        loi(IllegalArgumentException.class, "Mã khoản thu đã tồn tại",
                () -> tao(khoan("PDV", "Tên mới", "1"), false, 2));
        loi(IllegalArgumentException.class, "Tên khoản thu đã tồn tại",
                () -> tao(khoan("MOI", hopLe.getTenKhoanThu(), "1"), false, 2));
        chanAudit(AuditLogService.ACTION_CREATE, () -> tao(khoan(null, "Khoản bắt buộc rollback", "1"), false, 2));
        check(dem("khoan_thu") == 1 && dem("audit_log") == 1, "Tạo khoản bắt buộc không rollback.");

        KhoanThu tuSinh = khoan(null, "Phí chỉ mở sau ngày đầu kỳ", "2500");
        tuSinh.setNgayHieuLuc(LocalDate.of(NAM_KY, 11, 2));
        tuSinh.setNgayKetThuc(LocalDate.of(NAM_KY, 11, 30));
        dangNhap(1, AuthService.ROLE_TRUONG_BQT, AuthService.STATUS_HOAT_DONG);
        int idTuSinh = tao(tuSinh, false, 1);
        check(chuoi("SELECT ma_khoan_thu FROM khoan_thu WHERE id=" + idTuSinh).matches("KT-[0-9a-f]{17}")
                        && demLog("khoan_thu", idTuSinh, AuditLogService.ACTION_CREATE) == 1,
                "Sai mã tự sinh hoặc log của Trưởng BQT.");
        dangNhap(2, AuthService.ROLE_THANH_VIEN_BQT, AuthService.STATUS_HOAT_DONG);
        System.out.println("[PASS] UC08: kiểm tra đầu vào, phân quyền, tự sinh mã, tạo và rollback.");
        return batBuoc;
    }

    private int kiemTraTaoTuNguyen() throws Exception {
        String ten = "Quỹ thử \"Áo ấm\"";
        int id = tao(khoan(" ", ten, null), true, 2);
        String ma = chuoi("SELECT ma_khoan_thu FROM khoan_thu WHERE id=" + id);
        check(ma.matches("TN-[0-9a-f]{17}") && soTien("SELECT don_gia FROM khoan_thu WHERE id=" + id).signum() == 0,
                "Đợt tự nguyện phải có mã tự sinh và đơn giá bằng 0.");
        check(ten.equals(chuoi("SELECT JSON_UNQUOTE(JSON_EXTRACT(gia_tri_sau,'$.ten_khoan_thu')) "
                + "FROM audit_log WHERE doi_tuong='khoan_thu' AND doi_tuong_id=" + id)), "Sai JSON tên quỹ có dấu nháy.");
        loi(IllegalArgumentException.class, "Mã khoản thu đã tồn tại",
                () -> tao(khoan(ma, "Quỹ khác", "0"), true, 2));
        loi(IllegalArgumentException.class, "Tên khoản thu đã tồn tại",
                () -> tao(khoan(null, ten, "0"), true, 2));
        loi(IllegalArgumentException.class, "không áp dụng đơn giá",
                () -> tao(khoan(null, "Quỹ sai giá", "10"), true, 2));
        KhoanThu saiNgay = khoan(null, "Quỹ sai ngày", "0");
        saiNgay.setNgayKetThuc(saiNgay.getNgayHieuLuc().minusDays(1));
        loi(IllegalArgumentException.class, "Ngày kết thúc", () -> tao(saiNgay, true, 2));
        dangNhap(2, AuthService.ROLE_THANH_VIEN_BQT, "CHO_DUYET");
        loi(SecurityException.class, "không có quyền", () -> tao(khoan(null, "Quỹ chờ duyệt", "0"), true, 2));
        dangNhap(3, AuthService.ROLE_THU_QUY, AuthService.STATUS_HOAT_DONG);
        loi(SecurityException.class, "không có quyền", () -> tao(khoan(null, "Quỹ sai quyền", "0"), true, 3));
        dangNhap(2, AuthService.ROLE_THANH_VIEN_BQT, AuthService.STATUS_HOAT_DONG);
        int soKhoan = dem("khoan_thu");
        int soLog = dem("audit_log");
        chanAudit(AuditLogService.ACTION_CREATE, () -> tao(khoan(null, "Quỹ rollback", "0"), true, 2));
        check(dem("khoan_thu") == soKhoan && dem("audit_log") == soLog, "Tạo đợt tự nguyện không rollback.");
        System.out.println("[PASS] UC09: tự sinh mã, đơn giá 0, trùng dữ liệu, quyền và rollback.");
        return id;
    }

    private void kiemTraLapKyVaXuatExcel(int batBuoc, int tuNguyen) throws Exception {
        LocalDate moc = LocalDate.of(NAM_KY, 11, 1);
        KhoanThu quanLy = khoan("PQL", "Phí quản lý", "7000");
        quanLy.setNgayHieuLuc(moc);
        quanLy.setNgayKetThuc(moc);
        tao(quanLy, false, 2);
        KhoanThu hetHan = khoan("HET", "Phí đã hết hiệu lực", "10");
        hetHan.setNgayKetThuc(moc.minusDays(1));
        tao(hetHan, false, 2);

        int ky = lapKy(11, HAN_NOP);
        check(dem("phieu_thu") == 4 && demLog("ky_thu", ky, AuditLogService.ACTION_CREATE) == 1,
                "Kỳ tháng 11 phải có 4 phiếu và 1 log CREATE.");
        checkSnapshot(ky, batBuoc, "0");
        loi(IllegalArgumentException.class, "đã tồn tại", () -> lapKy(11, HAN_NOP));
        loi(IllegalArgumentException.class, "Tháng phải", () -> lapKy(13, HAN_NOP));
        loi(IllegalArgumentException.class, "Hạn nộp", () -> lapKy(12, HOM_NAY.minusDays(1)));
        dangNhap(3, AuthService.ROLE_THU_QUY, AuthService.STATUS_HOAT_DONG);
        loi(SecurityException.class, "không có quyền", () -> lapKy(12, HAN_NOP));
        dangNhap(2, AuthService.ROLE_THANH_VIEN_BQT, AuthService.STATUS_HOAT_DONG);
        lenh("UPDATE ho_khau SET trang_thai='NGUNG_SU_DUNG'");
        loi(IllegalStateException.class, "Không có phiếu đủ điều kiện", () -> lapKy(12, HAN_NOP));
        lenh("UPDATE ho_khau SET trang_thai='DANG_O' WHERE id IN (1,2)");
        int soLog = dem("audit_log");
        chanAudit(AuditLogService.ACTION_CREATE, () -> lapKy(12, HAN_NOP));
        check(dem("ky_thu") == 1 && dem("phieu_thu") == 4 && dem("audit_log") == soLog,
                "Giao dịch lập kỳ không rollback.");

        lenh("UPDATE phieu_thu SET so_tien_da_nop=100000, trang_thai='NOP_MOT_PHAN' "
                + "WHERE ky_thu_id=" + ky + " AND ho_khau_id=1 AND khoan_thu_id=" + batBuoc);
        kiemTraDoiGia(batBuoc, tuNguyen);
        lenh("UPDATE ho_khau SET dien_tich=90 WHERE id=1");
        checkSnapshot(ky, batBuoc, "100000");

        lenh("ALTER TABLE ho_khau MODIFY dien_tich DECIMAL(10,2) NULL");
        lenh("UPDATE ho_khau SET dien_tich=NULL WHERE id=2");
        try (Connection conn = mo()) {
            check(service.getCanHoThieuDienTich(conn).equals(List.of("P2")), "Sai danh sách thiếu diện tích.");
        }
        int kyThang12 = lapKy(12, HAN_NOP);
        try (Connection conn = mo()) {
            List<PhieuThu> phieu = service.getChiTietPhieuThu(kyThang12, conn);
            check(phieu.size() == 1 && phieu.get(0).getHoKhauId() == 1, "Sinh phiếu cho hộ thiếu diện tích.");
            List<KyThu> ds = service.getAllKyThu(conn);
            check(ds.stream().map(KyThu::getThang).toList().equals(List.of(12, 11))
                            && service.getKyThuByMonth(11, NAM_KY, conn).getId() == ky,
                    "Sai danh sách hoặc tìm kiếm kỳ thu theo tháng.");
        }

        kiemTraNgungApDung(batBuoc);
        checkSnapshot(ky, batBuoc, "100000");
        kiemTraExcel(ky);
        System.out.println("[PASS] UC10: sinh phiếu, không trùng kỳ, snapshot, hộ thiếu diện tích, rollback và Excel.");
    }

    private void kiemTraDoiGia(int batBuoc, int tuNguyen) throws Exception {
        loi(IllegalArgumentException.class, "", () -> doiGia(batBuoc, "-1000"));
        loi(IllegalArgumentException.class, "", () -> doiGia(batBuoc, "0"));
        loi(IllegalArgumentException.class, "Chỉ đổi đơn giá khoản thu bắt buộc", () -> doiGia(tuNguyen, "7000"));
        doiGia(batBuoc, "6000");
        loi(IllegalArgumentException.class, "trùng đơn giá", () -> doiGia(batBuoc, "6000"));
        int soLog = dem("audit_log");
        chanAudit(AuditLogService.ACTION_UPDATE, () -> doiGia(batBuoc, "7000"));
        check(tienBang(soTien("SELECT don_gia FROM khoan_thu WHERE id=" + batBuoc), "6000")
                        && dem("audit_log") == soLog && demLog("khoan_thu", batBuoc, AuditLogService.ACTION_UPDATE) == 1,
                "Đổi đơn giá hoặc rollback sai.");
    }

    private void kiemTraNgungApDung(int id) throws Exception {
        int soLog = dem("audit_log");
        chanAudit(AuditLogService.ACTION_UPDATE, () -> ngung(id, 2));
        check("DANG_AP_DUNG".equals(chuoi("SELECT trang_thai FROM khoan_thu WHERE id=" + id))
                && dem("audit_log") == soLog, "Ngừng áp dụng không rollback.");
        ngung(id, 2);
        check("NGUNG_AP_DUNG".equals(chuoi("SELECT trang_thai FROM khoan_thu WHERE id=" + id))
                && dem("audit_log") == soLog + 1, "Ngừng áp dụng hoặc log sai.");
        loi(IllegalArgumentException.class, "đã ngừng", () -> ngung(id, 2));
        loi(IllegalArgumentException.class, "Không tìm thấy", () -> ngung(Integer.MAX_VALUE, 2));
        dangNhap(3, AuthService.ROLE_THU_QUY, AuthService.STATUS_HOAT_DONG);
        loi(SecurityException.class, "không có quyền", () -> ngung(id, 3));
        dangNhap(2, AuthService.ROLE_THANH_VIEN_BQT, AuthService.STATUS_HOAT_DONG);
    }

    private void kiemTraExcel(int ky) throws Exception {
        Path file = Files.createTempFile("bluemoon-e3-", ".xlsx");
        try {
            Files.writeString(file, "Tệp cũ");
            chanAudit(AuditLogService.ACTION_EXPORT, () -> xuat(ky, file));
            check(Files.readString(file).equals("Tệp cũ"), "Đã ghi đè Excel cũ khi lỗi nhật ký.");
            check(xuat(ky, file), "Không xuất được thông báo thu.");
            try (var input = Files.newInputStream(file); var workbook = new XSSFWorkbook(input)) {
                var sheet = workbook.getSheetAt(0);
                check(sheet.getLastRowNum() == 4
                                && "Phí dịch vụ thử".equals(sheet.getRow(2).getCell(2).getStringCellValue())
                                && "327.566".equals(sheet.getRow(3).getCell(2).getStringCellValue())
                                && "786.066".equals(sheet.getRow(3).getCell(4).getStringCellValue()),
                        "Excel không khớp dữ liệu snapshot hoặc sai tiếng Việt.");
            }
            check(demLog("ky_thu", ky, AuditLogService.ACTION_EXPORT) == 1, "Sai số log EXPORT.");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private void checkSnapshot(int ky, int khoan, String daNop) throws SQLException {
        try (Connection conn = mo()) {
            PhieuThu p = service.getChiTietPhieuThu(ky, conn).stream()
                    .filter(row -> row.getHoKhauId() == 1 && row.getKhoanThuId() == khoan).findFirst().orElseThrow();
            check(tienBang(p.getDonGiaApDung(), "5001") && tienBang(p.getDienTichApDung(), "65.50")
                    && tienBang(p.getSoTienPhaiNop(), "327566") && tienBang(p.getSoTienDaNop(), daNop),
                    "Phiếu đã lập bị đổi đơn giá, diện tích hoặc số tiền.");
        }
    }

    private void taoDuLieuThu(Statement sql) throws SQLException {
        for (String bang : List.of("khoan_thu", "ho_khau", "ky_thu", "phieu_thu", "audit_log")) {
            sql.executeUpdate("CREATE TABLE " + database + "." + bang + " LIKE bluemoon_db." + bang);
        }
        sql.executeUpdate("CREATE TABLE " + database + ".users (id INT PRIMARY KEY) ENGINE=InnoDB");
        try (Connection conn = mo(); Statement st = conn.createStatement()) {
            st.executeUpdate("INSERT INTO users(id) VALUES (1),(2),(3)");
            st.executeUpdate("ALTER TABLE audit_log ADD FOREIGN KEY (user_id) REFERENCES users(id)");
            st.executeUpdate("ALTER TABLE ky_thu ADD FOREIGN KEY (nguoi_lap_id) REFERENCES users(id)");
            st.executeUpdate("""
                    ALTER TABLE phieu_thu
                    ADD FOREIGN KEY (ky_thu_id) REFERENCES ky_thu(id),
                    ADD FOREIGN KEY (ho_khau_id) REFERENCES ho_khau(id),
                    ADD FOREIGN KEY (khoan_thu_id) REFERENCES khoan_thu(id)
                    """);
            st.executeUpdate("""
                    INSERT INTO ho_khau(id, ma_can_ho, ten_chu_ho, dien_tich, ngay_lap, trang_thai) VALUES
                    (1,'P1','Hộ đang ở thứ nhất',65.50,'2020-01-01','DANG_O'),
                    (2,'P2','Hộ đang ở thứ hai',72,'2020-01-01','DANG_O'),
                    (3,'P3','Hộ đã chuyển đi',80,'2020-01-01','NGUNG_SU_DUNG')
                    """);
        }
    }

    private Connection mo() throws SQLException {
        Connection conn = MysqlConnection.getConnection();
        try {
            conn.setCatalog(database);
            try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery("SELECT DATABASE()")) {
                if (!rs.next() || !database.equals(rs.getString(1))) throw new SQLException("Sai database thử.");
            }
            return conn;
        } catch (SQLException e) {
            conn.close();
            throw e;
        }
    }

    private void chanAudit(String hanhDong, KiemThu thaoTac) throws Exception {
        lenh("""
                CREATE TRIGGER test_e3_audit BEFORE INSERT ON audit_log FOR EACH ROW
                BEGIN
                    IF NEW.hanh_dong='%s' THEN
                        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E3_TEST_AUDIT';
                    END IF;
                END
                """.formatted(hanhDong));
        try {
            SQLException e = loi(SQLException.class, "E3_TEST_AUDIT", thaoTac);
            check("45000".equals(e.getSQLState()), "Sai nguyên nhân lỗi audit.");
        } finally {
            lenh("DROP TRIGGER test_e3_audit");
        }
    }

    private int tao(KhoanThu kt, boolean tuNguyen, int nguoiDung) throws SQLException {
        try (Connection conn = mo()) {
            return tuNguyen ? service.createKhoanThuTuNguyen(kt, nguoiDung, conn)
                    : service.createKhoanThuBatBuoc(kt, nguoiDung, conn);
        }
    }

    private int lapKy(int thang, LocalDate han) throws SQLException {
        try (Connection conn = mo()) {
            return service.lapKyThu(thang, NAM_KY, han, "Kỳ thu thử", conn);
        }
    }

    private void doiGia(int id, String gia) throws SQLException {
        try (Connection conn = mo()) {
            service.updateDonGia(id, new BigDecimal(gia), HOM_NAY, 2, conn);
        }
    }

    private void ngung(int id, int nguoiDung) throws SQLException {
        try (Connection conn = mo()) {
            service.ngungApDung(id, nguoiDung, conn);
        }
    }

    private boolean xuat(int id, Path file) throws SQLException {
        try (Connection conn = mo()) {
            return service.xuatThongBaoThu(id, file.toFile(), conn);
        }
    }

    private void lenh(String sql) throws SQLException {
        try (Connection conn = mo(); Statement st = conn.createStatement()) {
            st.executeUpdate(sql);
        }
    }

    private int dem(String bang) throws SQLException {
        return soTien("SELECT COUNT(*) FROM " + bang).intValueExact();
    }

    private int demLog(String doiTuong, int id, String hanhDong) throws SQLException {
        return soTien("SELECT COUNT(*) FROM audit_log WHERE doi_tuong='" + doiTuong
                + "' AND doi_tuong_id=" + id + " AND hanh_dong='" + hanhDong + "'").intValueExact();
    }

    private BigDecimal soTien(String sql) throws SQLException {
        return new BigDecimal(chuoi(sql));
    }

    private String chuoi(String sql) throws SQLException {
        try (Connection conn = mo(); Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            if (!rs.next()) throw new AssertionError("Thiếu kết quả kiểm thử.");
            return rs.getString(1);
        }
    }

    private static KhoanThu khoan(String ma, String ten, String gia) {
        KhoanThu kt = new KhoanThu();
        kt.setMaKhoanThu(ma);
        kt.setTenKhoanThu(ten);
        kt.setDonGia(gia == null ? null : new BigDecimal(gia));
        kt.setNgayHieuLuc(HOM_NAY.minusDays(1));
        return kt;
    }

    private static void dangNhap(int id, String vaiTro, String trangThai) {
        User user = new User();
        user.setId(id);
        user.setRole(vaiTro);
        user.setTrangThai(trangThai);
        SessionManager.setCurrentUser(user);
    }

    private static boolean tienBang(BigDecimal tien, String giaTri) {
        return tien.compareTo(new BigDecimal(giaTri)) == 0;
    }

    private static void check(boolean dung, String thongBao) {
        if (!dung) throw new AssertionError(thongBao);
    }

    private static <E extends Exception> E loi(Class<E> loai, String thongBao, KiemThu thaoTac) throws Exception {
        try {
            thaoTac.chay();
        } catch (Exception e) {
            if (!loai.isInstance(e) || e.getMessage() == null || !e.getMessage().contains(thongBao)) throw e;
            return loai.cast(e);
        }
        throw new AssertionError("Cần từ chối thao tác: " + thongBao);
    }

    @FunctionalInterface
    private interface KiemThu {
        void chay() throws Exception;
    }
}
