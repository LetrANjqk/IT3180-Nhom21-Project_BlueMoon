import models.CongNoItem;
import models.KyThu;
import models.NopTien;
import models.PhieuThu;
import models.User;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import services.AuthService;
import services.ThuPhiService;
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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Chạy main từ thư mục dự án với MySQL cục bộ. Ca ghi chỉ dùng database thử nạp từ schema. */
public class ThuPhiServiceTest {
    private static final int KY_T11 = 1;
    private static final int HO_P1804 = 8;
    private static final int PHI_QUAN_LY = 2;
    private static final int PHIEU_P1804 = 16;
    private static final int THU_QUY = 3;
    private static final LocalDate NGAY_NOP = LocalDate.of(2026, 11, 23);

    private final String database;
    private final ThuPhiService service;

    private ThuPhiServiceTest(String database) {
        this.database = database;
        service = new ThuPhiService(this::moDatabaseThu);
    }

    public static void main(String[] args) throws Exception {
        String database = "bm_test_e4_" + UUID.randomUUID().toString().replace("-", "");
        ThuPhiServiceTest test = new ThuPhiServiceTest(database);
        try (Connection source = MysqlConnection.getConnection(); Statement admin = source.createStatement()) {
            check("bluemoon_db".equals(source.getCatalog()), "db.properties phải trỏ đến bluemoon_db.");
            admin.executeUpdate("CREATE DATABASE " + database + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            try {
                test.napSeed();
                test.kiemTraCongNoSeed();
                test.kiemTraThuVaHuy();
                test.kiemTraTuNguyen();
                test.kiemTraCongNoSeed();
            } finally {
                SessionManager.clearSession();
                admin.executeUpdate("DROP DATABASE " + database);
                System.out.println("Đã dọn database thử " + database);
            }
        }
    }

    private void kiemTraCongNoSeed() throws Exception {
        dangNhap(2, AuthService.ROLE_THANH_VIEN_BQT);
        tuChoi(SecurityException.class, () -> service.getLichSuNopTien(HO_P1804));
        List<CongNoItem> rows = service.getCongNo(KY_T11, null, null, null);
        BigDecimal tongNo = rows.stream().map(CongNoItem::getSoTienConThieu).reduce(BigDecimal.ZERO, BigDecimal::add);
        check(rows.size() == 7 && rows.stream().map(CongNoItem::getMaCanHo).distinct().count() == 4,
                "Seed phải có 7 phiếu công nợ của 4 căn hộ.");
        tienBang(tongNo, "3789000", "Sai tổng công nợ T11/2026.");
        tienBang(so("SELECT SUM(so_tien_nop) FROM nop_tien WHERE trang_thai='HOP_LE' AND phieu_thu_id IS NOT NULL"),
                "7354800", "Sai tổng thu bắt buộc hợp lệ của seed.");
        tienBang(so("SELECT SUM(so_tien_nop) FROM nop_tien WHERE trang_thai='HOP_LE' AND phieu_thu_id IS NULL"),
                "1000000", "Sai tổng tự nguyện hợp lệ của seed.");

        List<CongNoItem> p1804 = service.getCongNo(KY_T11, PHI_QUAN_LY, " p1804 ", "NOP_MOT_PHAN");
        check(p1804.size() == 1 && "P1804".equals(p1804.get(0).getMaCanHo()), "Sai bộ lọc kết hợp UC12.");
        tienBang(p1804.get(0).getSoTienDaNop(), "200000", "Đã cộng nhầm giao dịch hủy BL-202611-0021.");
        tienBang(p1804.get(0).getSoTienConThieu(), "360000", "Sai phần còn thiếu của P1804.");
        long quaHan = Math.max(0, ChronoUnit.DAYS.between(LocalDate.of(2026, 11, 25),
                LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))));
        check(p1804.get(0).getSoNgayQuaHan() == quaHan, "Sai số ngày quá hạn.");
        check(service.getCongNo(KY_T11, PHI_QUAN_LY, "P1804", "CHUA_NOP").isEmpty(), "Sai trạng thái công nợ.");
        check(service.getCongNo(KY_T11, null, "%", null).isEmpty(), "Mã căn hộ bị coi là ký tự đại diện.");
        check(service.getCongNo(KY_T11, 3, null, null).isEmpty(), "Quỹ tự nguyện xuất hiện trong công nợ.");

        Path file = Files.createTempFile("bluemoon-cong-no-test-", ".xlsx");
        try {
            KyThu ky = service.getDanhSachKyThu().get(KY_T11);
            check(service.xuatExcelCongNo(ky, p1804, file.toFile()), "Xuất danh sách công nợ thất bại.");
            try (var in = Files.newInputStream(file); var workbook = new XSSFWorkbook(in)) {
                var sheet = workbook.getSheetAt(0);
                check(sheet.getLastRowNum() == 3, "Excel có dữ liệu ngoài bộ lọc.");
                var row = sheet.getRow(3);
                check("P1804".equals(row.getCell(0).getStringCellValue())
                        && "Phí quản lý chung cư".equals(row.getCell(3).getStringCellValue())
                        && "360.000".equals(row.getCell(6).getStringCellValue())
                        && "Nộp một phần".equals(row.getCell(7).getStringCellValue()), "Excel không khớp dữ liệu công nợ.");
            }
        } finally {
            Files.deleteIfExists(file);
        }
        System.out.println("[PASS] UC12: số liệu seed, HOP_LE, bộ lọc, quá hạn, quyền xem và Excel.");
    }

    private void kiemTraThuVaHuy() throws Exception {
        dangNhap(THU_QUY, AuthService.ROLE_THU_QUY);
        kiemTraPhieu("200000", "NOP_MOT_PHAN");
        NopTien motPhan = nopPhi("100000");
        check("BL-202611-0022".equals(motPhan.getMaBienLai()), "Sai mã biên lai tiếp nối seed.");
        kiemTraPhieu("300000", "NOP_MOT_PHAN");
        tuChoi(IllegalArgumentException.class, () -> nopPhi("260001"));

        NopTien nopDu = nopPhi("260000");
        check("BL-202611-0023".equals(nopDu.getMaBienLai()), "Mã biên lai không tăng đúng thứ tự.");
        kiemTraPhieu("560000", "DA_NOP");
        check(service.getPhieuThuCanThu(HO_P1804).stream().map(PhieuThu::getId).noneMatch(id -> id == PHIEU_P1804),
                "Phiếu đã nộp đủ vẫn xuất hiện trong danh sách thu.");
        check(service.getCongNo(KY_T11, PHI_QUAN_LY, "P1804", null).isEmpty(), "Phiếu nộp đủ vẫn còn trong công nợ.");
        tuChoi(IllegalStateException.class, () -> nopPhi("1"));
        tuChoi(IllegalArgumentException.class, () -> service.cancelPayment(nopDu.getId(), " ", THU_QUY));
        kiemTraPhieu("560000", "DA_NOP");

        service.cancelPayment(nopDu.getId(), "Kiểm thử hủy khoản nộp đủ", THU_QUY);
        kiemTraPhieu("300000", "NOP_MOT_PHAN");
        NopTien daHuy = service.getLichSuNopTien(HO_P1804).stream().filter(n -> n.getId() == nopDu.getId())
                .findFirst().orElseThrow();
        check("DA_HUY".equals(daHuy.getTrangThai()) && daHuy.getLyDoDieuChinh().contains("Kiểm thử"),
                "Giao dịch hủy thiếu trạng thái hoặc lý do.");
        tienBang(daHuy.getSoTienNop(), "260000", "Hủy giao dịch làm đổi số tiền của biên lai.");
        tienBang(so("SELECT COUNT(*) FROM audit_log WHERE doi_tuong='nop_tien' AND hanh_dong='CANCEL'"
                        + " AND doi_tuong_id=" + nopDu.getId()
                        + " AND JSON_UNQUOTE(JSON_EXTRACT(gia_tri_truoc,'$.trang_thai'))='HOP_LE'"
                        + " AND JSON_UNQUOTE(JSON_EXTRACT(gia_tri_sau,'$.trang_thai'))='DA_HUY'"),
                "1", "Thiếu log CANCEL trước/sau.");
        tuChoi(IllegalStateException.class, () -> service.cancelPayment(nopDu.getId(), "Hủy lần hai", THU_QUY));
        tuChoi(IllegalStateException.class, () -> service.getNoiDungBienLai(nopDu.getId()));

        kiemTraRollback(motPhan.getId());
        service.cancelPayment(motPhan.getId(), "Trả phiếu về số liệu seed", THU_QUY);
        kiemTraPhieu("200000", "NOP_MOT_PHAN");
        System.out.println("[PASS] UC11: nộp nhiều đợt, nộp đủ, chặn nộp vượt, biên lai, hủy và rollback.");
    }

    private void kiemTraRollback(int giaoDich) throws Exception {
        BigDecimal soNop = so("SELECT COUNT(*) FROM nop_tien");
        BigDecimal soLog = so("SELECT COUNT(*) FROM audit_log");
        lenh("""
                CREATE TRIGGER test_e4_audit BEFORE INSERT ON audit_log FOR EACH ROW
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='E4_TEST_AUDIT'
                """);
        try {
            for (KiemThu thaoTac : List.<KiemThu>of(() -> nopPhi("50"),
                    () -> service.cancelPayment(giaoDich, "Hủy thử khi audit lỗi", THU_QUY))) {
                SQLException loi = tuChoi(SQLException.class, thaoTac);
                check("45000".equals(loi.getSQLState()) && loi.getMessage().contains("E4_TEST_AUDIT"),
                        "Không gặp lỗi audit thử.");
            }
            kiemTraPhieu("300000", "NOP_MOT_PHAN");
            check(so("SELECT COUNT(*) FROM nop_tien").compareTo(soNop) == 0
                            && so("SELECT COUNT(*) FROM audit_log").compareTo(soLog) == 0
                            && "HOP_LE".equals(chuoi("SELECT trang_thai FROM nop_tien WHERE id=" + giaoDich)),
                    "Lỗi audit làm thay đổi giao dịch hoặc nhật ký.");
        } finally {
            lenh("DROP TRIGGER test_e4_audit");
        }
    }

    private void kiemTraTuNguyen() throws Exception {
        dangNhap(THU_QUY, AuthService.ROLE_THU_QUY);
        tuChoi(IllegalArgumentException.class, () -> nopTuNguyen("0"));
        tuChoi(IllegalArgumentException.class, () -> nopTuNguyen("-1"));
        NopTien n = nopTuNguyen("50000");
        check(n.getPhieuThuId() == null, "Khoản tự nguyện bị gắn vào phiếu bắt buộc.");
        kiemTraPhieu("200000", "NOP_MOT_PHAN");
        service.cancelPayment(n.getId(), "Kiểm thử hủy khoản tự nguyện", THU_QUY);
        System.out.println("[PASS] UC11: thu và hủy khoản tự nguyện, chặn số tiền không dương.");
    }

    private NopTien nopPhi(String tien) throws SQLException {
        return service.recordPayment(PHIEU_P1804, HO_P1804, PHI_QUAN_LY, new BigDecimal(tien),
                NGAY_NOP, "Người nộp thử", ThuPhiService.TIEN_MAT, THU_QUY);
    }

    private NopTien nopTuNguyen(String tien) throws SQLException {
        return service.recordPayment(null, HO_P1804, 3, new BigDecimal(tien),
                NGAY_NOP, "Người nộp thử", ThuPhiService.CHUYEN_KHOAN, THU_QUY);
    }

    private void kiemTraPhieu(String daNop, String trangThai) throws SQLException {
        tienBang(so("SELECT so_tien_da_nop FROM phieu_thu WHERE id=" + PHIEU_P1804), daNop, "Sai tiền đã nộp trên phiếu.");
        check(trangThai.equals(chuoi("SELECT trang_thai FROM phieu_thu WHERE id=" + PHIEU_P1804)), "Sai trạng thái phiếu.");
    }

    private void napSeed() throws Exception {
        String schema = Files.readString(Path.of("database", "bluemoon_schema.sql"));
        int dauBang = schema.indexOf("CREATE TABLE users");
        check(dauBang >= 0, "Không tìm thấy phần tạo bảng trong schema.");
        String body = schema.substring(dauBang).replaceAll("(?m)^\\h*--[^\\r\\n]*", "");
        try (Connection conn = moDatabaseThu(); Statement st = conn.createStatement()) {
            for (String chunk : body.split("(?m);\\h*(?:\\R|$)")) {
                String sql = chunk.strip();
                if (sql.isEmpty() || sql.matches("(?is)^SELECT\\s.*")) continue;
                check(sql.matches("(?is)^(CREATE TABLE|CREATE(?: UNIQUE)? INDEX|INSERT INTO)\\s+.*")
                                && !sql.toLowerCase(Locale.ROOT).contains("bluemoon_db"),
                        "Schema có câu lệnh ngoài phạm vi database thử.");
                st.executeUpdate(sql);
            }
        }
    }

    private Connection moDatabaseThu() throws SQLException {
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

    private void lenh(String sql) throws SQLException {
        try (Connection conn = moDatabaseThu(); Statement st = conn.createStatement()) {
            st.executeUpdate(sql);
        }
    }

    private BigDecimal so(String sql) throws SQLException {
        return new BigDecimal(chuoi(sql));
    }

    private String chuoi(String sql) throws SQLException {
        try (Connection conn = moDatabaseThu(); Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            if (!rs.next()) throw new AssertionError("Không tìm thấy dữ liệu kiểm thử.");
            return rs.getString(1);
        }
    }

    private static void dangNhap(int id, String vaiTro) {
        User user = new User();
        user.setId(id);
        user.setRole(vaiTro);
        user.setTrangThai(AuthService.STATUS_HOAT_DONG);
        SessionManager.setCurrentUser(user);
    }

    private static void tienBang(BigDecimal tien, String giaTri, String thongBao) {
        check(tien.compareTo(new BigDecimal(giaTri)) == 0, thongBao);
    }

    private static void check(boolean dung, String thongBao) {
        if (!dung) throw new AssertionError(thongBao);
    }

    private static <E extends Exception> E tuChoi(Class<E> loai, KiemThu thaoTac) throws Exception {
        try {
            thaoTac.chay();
        } catch (Exception e) {
            if (!loai.isInstance(e)) throw e;
            return loai.cast(e);
        }
        throw new AssertionError("Thiếu từ chối " + loai.getSimpleName());
    }

    @FunctionalInterface
    private interface KiemThu {
        void chay() throws Exception;
    }
}
