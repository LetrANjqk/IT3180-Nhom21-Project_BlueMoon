package services;

import models.CongNoItem;
import models.HoKhau;
import models.KhoanThu;
import models.KyThu;
import models.NopTien;
import models.PhieuThu;
import models.User;
import utils.ExcelExporter;
import utils.MysqlConnection;
import utils.SessionManager;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class ThuPhiService {
    public static final String TIEN_MAT = "TIEN_MAT";
    public static final String CHUYEN_KHOAN = "CHUYEN_KHOAN";
    public static final String HOP_LE = "HOP_LE";
    public static final String DA_HUY = "DA_HUY";

    private static final ZoneId MUI_GIO = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter NGAY = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final DateTimeFormatter THANG_BIEN_LAI = DateTimeFormatter.ofPattern("uuuuMM");
    private static final List<String> COT_CONG_NO = List.of("Mã căn hộ", "Chủ hộ", "SĐT liên hệ",
            "Khoản thu", "Phải nộp (VNĐ)", "Đã nộp (VNĐ)", "Còn thiếu (VNĐ)", "Trạng thái", "Số ngày quá hạn");
    private static final String COT_PHIEU = "p.id, p.ky_thu_id, p.ho_khau_id, p.khoan_thu_id, "
            + "p.don_gia_ap_dung, p.dien_tich_ap_dung, p.so_tien_phai_nop, p.so_tien_da_nop, p.trang_thai";

    @FunctionalInterface
    public interface ConnectionProvider {
        Connection open() throws SQLException;
    }

    private final ConnectionProvider connections;
    private final AuditLogService auditLogService = new AuditLogService();

    public ThuPhiService() {
        this(MysqlConnection::getConnection);
    }

    public ThuPhiService(ConnectionProvider connections) {
        this.connections = Objects.requireNonNull(connections, "connections");
    }

    public List<HoKhau> getDanhSachHoKhau() throws SQLException {
        requireThuPhiUser();
        String sql = """
                SELECT h.id, h.ma_can_ho, h.ten_chu_ho, h.trang_thai FROM ho_khau h
                WHERE h.trang_thai = 'DANG_O'
                    OR EXISTS (SELECT 1 FROM nop_tien n WHERE n.ho_khau_id = h.id)
                ORDER BY h.ma_can_ho, h.id
                """;
        List<HoKhau> danhSach = new ArrayList<>();
        try (Connection conn = connections.open();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                HoKhau ho = new HoKhau();
                ho.setId(rs.getInt("id"));
                ho.setMaCanHo(rs.getString("ma_can_ho"));
                ho.setTenChuHo(rs.getString("ten_chu_ho"));
                ho.setTrangThai(rs.getString("trang_thai"));
                danhSach.add(ho);
            }
        }
        return danhSach;
    }

    public Map<Integer, KhoanThu> getDanhMucKhoanThu() throws SQLException {
        requireCongNoUser();
        String sql = """
                SELECT id, ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, don_gia, ngay_hieu_luc,
                       ngay_ket_thuc, trang_thai, mo_ta, created_at
                FROM khoan_thu ORDER BY ten_khoan_thu, id
                """;
        Map<Integer, KhoanThu> danhMuc = new LinkedHashMap<>();
        try (Connection conn = connections.open();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                KhoanThu kt = new KhoanThu(rs.getInt("id"), rs.getString("ma_khoan_thu"),
                        rs.getString("ten_khoan_thu"), rs.getString("loai_khoan_thu"), rs.getBigDecimal("don_gia"),
                        rs.getObject("ngay_hieu_luc", LocalDate.class), rs.getObject("ngay_ket_thuc", LocalDate.class),
                        rs.getString("trang_thai"), rs.getString("mo_ta"), rs.getObject("created_at", LocalDateTime.class));
                danhMuc.put(kt.getId(), kt);
            }
        }
        return danhMuc;
    }

    public Map<Integer, KyThu> getDanhSachKyThu() throws SQLException {
        requireCongNoUser();
        String sql = """
                SELECT id, thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu
                FROM ky_thu ORDER BY nam DESC, thang DESC
                """;
        Map<Integer, KyThu> danhSach = new LinkedHashMap<>();
        try (Connection conn = connections.open();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                KyThu ky = new KyThu(rs.getInt("id"), rs.getInt("thang"), rs.getInt("nam"),
                        rs.getObject("han_nop", LocalDate.class), rs.getObject("ngay_lap", LocalDate.class),
                        rs.getInt("nguoi_lap_id"), rs.getString("ghi_chu"));
                danhSach.put(ky.getId(), ky);
            }
        }
        return danhSach;
    }

    public List<PhieuThu> getPhieuThuCanThu(int hoKhauId) throws SQLException {
        requireThuPhiUser();
        String sql = "SELECT " + COT_PHIEU + "\n" + """
                 FROM phieu_thu p
                 JOIN ky_thu ky ON ky.id = p.ky_thu_id
                 JOIN khoan_thu k ON k.id = p.khoan_thu_id
                 WHERE p.ho_khau_id = ? AND k.loai_khoan_thu = 'BAT_BUOC'
                   AND p.so_tien_da_nop < p.so_tien_phai_nop
                 ORDER BY ky.nam, ky.thang, k.ten_khoan_thu, p.id
                 """;
        List<PhieuThu> danhSach = new ArrayList<>();
        try (Connection conn = connections.open();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, hoKhauId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) danhSach.add(mapPhieuThu(rs));
            }
        }
        return danhSach;
    }

    public List<NopTien> getLichSuNopTien(int hoKhauId) throws SQLException {
        requireThuPhiUser();
        List<NopTien> danhSach = new ArrayList<>();
        try (Connection conn = connections.open();
             PreparedStatement ps = conn.prepareStatement("""
                     SELECT * FROM nop_tien WHERE ho_khau_id = ? ORDER BY ngay_nop DESC, id DESC
                     """)) {
            ps.setInt(1, hoKhauId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) danhSach.add(mapNopTien(rs));
            }
        }
        return danhSach;
    }

    public List<CongNoItem> getCongNo(int kyThuId, Integer khoanThuId, String maCanHo, String trangThai)
            throws SQLException {
        requireCongNoUser();
        if (kyThuId <= 0 || khoanThuId != null && khoanThuId <= 0) {
            throw new IllegalArgumentException("Kỳ thu hoặc khoản thu không hợp lệ.");
        }
        if (trangThai != null && !"CHUA_NOP".equals(trangThai) && !"NOP_MOT_PHAN".equals(trangThai)) {
            throw new IllegalArgumentException("Trạng thái công nợ không hợp lệ.");
        }
        String ma = maCanHo == null ? "" : maCanHo.strip();
        List<Object> params = new ArrayList<>(List.of(kyThuId, kyThuId));
        // Tổng đã nộp lấy từ sổ giao dịch, kể cả khi số tổng lưu trên phiếu chưa được đồng bộ.
        StringBuilder sql = new StringBuilder("""
                SELECT h.ma_can_ho, h.ten_chu_ho, h.so_dien_thoai, k.ten_khoan_thu, ky.han_nop,
                       p.so_tien_phai_nop, COALESCE(da_thu.so_tien, 0) AS da_nop
                FROM phieu_thu p
                JOIN ky_thu ky ON ky.id = p.ky_thu_id
                JOIN ho_khau h ON h.id = p.ho_khau_id
                JOIN khoan_thu k ON k.id = p.khoan_thu_id
                LEFT JOIN (
                    SELECT n.phieu_thu_id, SUM(n.so_tien_nop) AS so_tien
                    FROM nop_tien n JOIN phieu_thu ph ON ph.id = n.phieu_thu_id
                    WHERE ph.ky_thu_id = ? AND n.trang_thai = 'HOP_LE'
                    GROUP BY n.phieu_thu_id
                ) da_thu ON da_thu.phieu_thu_id = p.id
                WHERE p.ky_thu_id = ? AND k.loai_khoan_thu = 'BAT_BUOC'
                  AND COALESCE(da_thu.so_tien, 0) < p.so_tien_phai_nop
                """);
        if (khoanThuId != null) {
            sql.append(" AND p.khoan_thu_id = ?");
            params.add(khoanThuId);
        }
        if (!ma.isEmpty()) {
            sql.append(" AND LOCATE(?, h.ma_can_ho) > 0");
            params.add(ma);
        }
        if ("CHUA_NOP".equals(trangThai)) {
            sql.append(" AND COALESCE(da_thu.so_tien, 0) = 0");
        } else if ("NOP_MOT_PHAN".equals(trangThai)) {
            sql.append(" AND COALESCE(da_thu.so_tien, 0) > 0");
        }
        sql.append(" ORDER BY h.ma_can_ho, h.id, k.ten_khoan_thu, p.id");

        LocalDate homNay = LocalDate.now(MUI_GIO);
        List<CongNoItem> danhSach = new ArrayList<>();
        try (Connection conn = connections.open();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PhieuThu phieu = new PhieuThu();
                    phieu.setSoTienPhaiNop(rs.getBigDecimal("so_tien_phai_nop"));
                    phieu.setSoTienDaNop(rs.getBigDecimal("da_nop"));
                    long quaHan = Math.max(0, ChronoUnit.DAYS.between(rs.getObject("han_nop", LocalDate.class), homNay));
                    danhSach.add(new CongNoItem(rs.getString("ma_can_ho"), rs.getString("ten_chu_ho"),
                            rs.getString("so_dien_thoai"), rs.getString("ten_khoan_thu"),
                            phieu.getSoTienPhaiNop(), phieu.getSoTienDaNop(), phieu.getSoTienConThieu(), quaHan));
                }
            }
        }
        return danhSach;
    }

    public NopTien recordPayment(Integer phieuThuId, int hoKhauId, int khoanThuId, BigDecimal soTienNop,
                                 LocalDate ngayNop, String nguoiNop, String hinhThuc, int userId)
            throws SQLException {
        return recordPayment(phieuThuId, hoKhauId, khoanThuId, soTienNop, ngayNop, nguoiNop, hinhThuc,
                userId, false);
    }

    public NopTien recordPayment(Integer phieuThuId, int hoKhauId, int khoanThuId, BigDecimal soTienNop,
                                 LocalDate ngayNop, String nguoiNop, String hinhThuc, int userId,
                                 boolean xacNhanDotDaKetThuc) throws SQLException {
        requireThuPhiUser(userId);
        BigDecimal soTien = kiemTraSoTien(soTienNop);
        if (ngayNop == null || ngayNop.getYear() < 1000 || ngayNop.isAfter(LocalDate.now(MUI_GIO))) {
            throw new IllegalArgumentException("Ngày nộp bắt buộc và không được sau ngày hiện tại.");
        }
        String tenNguoiNop = nguoiNop == null ? "" : nguoiNop.strip();
        if (tenNguoiNop.length() < 2 || tenNguoiNop.length() > 100) {
            throw new IllegalArgumentException("Tên người nộp phải có từ 2 đến 100 ký tự.");
        }
        if (!TIEN_MAT.equals(hinhThuc) && !CHUYEN_KHOAN.equals(hinhThuc)) {
            throw new IllegalArgumentException("Chọn hình thức tiền mặt hoặc chuyển khoản.");
        }
        if (hoKhauId <= 0 || khoanThuId <= 0 || phieuThuId != null && phieuThuId <= 0) {
            throw new IllegalArgumentException("Hộ hoặc khoản thu không hợp lệ.");
        }

        String thangBienLai = ngayNop.format(THANG_BIEN_LAI);
        try (Connection conn = connections.open()) {
            // Khóa theo tháng ngăn hai phiên lấy cùng số thứ tự. Kết nối riêng giải phóng khóa khi đóng.
            khoaThangBienLai(conn, thangBienLai);
            conn.setAutoCommit(false);
            try {
                kiemTraHoDangO(conn, hoKhauId);
                PhieuThu phieu = null;
                if (phieuThuId == null) {
                    kiemTraDotTuNguyen(conn, khoanThuId, ngayNop, xacNhanDotDaKetThuc);
                } else {
                    phieu = khoaPhieuThu(conn, phieuThuId);
                    if (phieu.getHoKhauId() != hoKhauId || phieu.getKhoanThuId() != khoanThuId) {
                        throw new IllegalArgumentException("Phiếu thu không khớp hộ hoặc khoản thu đã chọn.");
                    }
                    BigDecimal conThieu = phieu.getSoTienConThieu();
                    if (conThieu.signum() == 0) throw new IllegalStateException("Khoản thu này đã được nộp đủ.");
                    if (soTien.compareTo(conThieu) > 0) {
                        throw new IllegalArgumentException("Số tiền vượt quá số còn thiếu: " + dinhDangTien(conThieu) + " VNĐ.");
                    }
                }
                String maBienLai = sinhMaBienLai(conn, thangBienLai);
                int giaoDichId = themGiaoDich(conn, maBienLai, phieuThuId, hoKhauId, khoanThuId, soTien,
                        ngayNop, tenNguoiNop, hinhThuc, userId);
                if (phieu != null) {
                    capNhatPhieuThu(conn, phieu, phieu.getSoTienDaNop().add(soTien));
                }
                NopTien ketQua = timGiaoDich(conn, giaoDichId, false);
                auditLogService.log(conn, userId, AuditLogService.ACTION_CREATE, "nop_tien", giaoDichId,
                        null, jsonGiaoDich(conn, giaoDichId), "Ghi nhận khoản nộp");
                conn.commit();
                return ketQua;
            } catch (SQLException | RuntimeException e) {
                rollback(conn, e);
                throw e;
            }
        }
    }

    public void cancelPayment(int nopTienId, String lyDo, int userId) throws SQLException {
        requireThuPhiUser(userId);
        String lyDoHuy = lyDo == null ? "" : lyDo.strip();
        if (lyDoHuy.isEmpty() || lyDoHuy.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 65535) {
            throw new IllegalArgumentException("Lý do hủy bắt buộc và phải vừa trong trường ghi chú.");
        }
        try (Connection conn = connections.open()) {
            conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            conn.setAutoCommit(false);
            try {
                NopTien giaoDich = timGiaoDich(conn, nopTienId, false);
                // Khóa phiếu thu trước giao dịch, cùng thứ tự ghi khoản nộp.
                PhieuThu phieu = giaoDich.getPhieuThuId() == null ? null
                        : khoaPhieuThu(conn, giaoDich.getPhieuThuId());
                giaoDich = timGiaoDich(conn, nopTienId, true);
                if (!HOP_LE.equals(giaoDich.getTrangThai())) {
                    throw new IllegalStateException("Giao dịch này đã được hủy.");
                }
                String truoc = jsonGiaoDich(conn, nopTienId);
                try (PreparedStatement ps = conn.prepareStatement("""
                        UPDATE nop_tien SET trang_thai = 'DA_HUY', ly_do_dieu_chinh = ? WHERE id = ?
                        """)) {
                    ps.setString(1, lyDoHuy);
                    ps.setInt(2, nopTienId);
                    ps.executeUpdate();
                }
                if (phieu != null) {
                    try (PreparedStatement ps = conn.prepareStatement("""
                            SELECT COALESCE(SUM(so_tien_nop), 0) FROM nop_tien
                            WHERE phieu_thu_id = ? AND trang_thai = 'HOP_LE'
                            """)) {
                        ps.setInt(1, phieu.getId());
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) throw new SQLException("Không tính được tổng tiền đã nộp.");
                            capNhatPhieuThu(conn, phieu, rs.getBigDecimal(1));
                        }
                    }
                }
                auditLogService.log(conn, userId, AuditLogService.ACTION_CANCEL, "nop_tien", nopTienId,
                        truoc, jsonGiaoDich(conn, nopTienId), lyDoHuy);
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                rollback(conn, e);
                throw e;
            }
        }
    }

    public List<List<String>> getNoiDungBienLai(int nopTienId) throws SQLException {
        requireThuPhiUser();
        try (Connection conn = connections.open()) {
            return docNoiDungBienLai(conn, nopTienId, false);
        }
    }

    public boolean xuatBienLai(int nopTienId, File file) throws SQLException {
        int userId = requireThuPhiUser();
        try (Connection conn = connections.open()) {
            conn.setAutoCommit(false);
            try {
                List<List<String>> noiDung = docNoiDungBienLai(conn, nopTienId, true);
                return xuatBangExcel(conn, file, "BIÊN LAI THU TIỀN", List.of("Nội dung", "Thông tin"),
                        noiDung, userId, "nop_tien", nopTienId, "Xuất biên lai");
            } catch (SQLException | RuntimeException e) {
                rollback(conn, e);
                throw e;
            }
        }
    }

    public boolean xuatExcelCongNo(KyThu kyThu, List<CongNoItem> danhSach, File file) throws SQLException {
        int userId = requireCongNoUser();
        if (kyThu == null || kyThu.getId() <= 0 || danhSach == null || danhSach.isEmpty()) {
            throw new IllegalArgumentException("Chọn kỳ thu có công nợ để xuất.");
        }
        String tieuDe = "DANH SÁCH CÔNG NỢ KỲ %02d/%d".formatted(kyThu.getThang(), kyThu.getNam());
        List<List<String>> rows = danhSach.stream().map(item -> List.of(
                item.getMaCanHo(), item.getTenChuHo(), item.getSoDienThoai() == null ? "" : item.getSoDienThoai(),
                item.getTenKhoanThu(), dinhDangTien(item.getSoTienPhaiNop()), dinhDangTien(item.getSoTienDaNop()),
                dinhDangTien(item.getSoTienConThieu()), item.getSoTienDaNop().signum() == 0 ? "Chưa nộp" : "Nộp một phần",
                Long.toString(item.getSoNgayQuaHan()))).toList();
        try (Connection conn = connections.open()) {
            conn.setAutoCommit(false);
            try {
                return xuatBangExcel(conn, file, tieuDe, COT_CONG_NO, rows, userId, "ky_thu", kyThu.getId(),
                        "Xuất danh sách công nợ");
            } catch (SQLException | RuntimeException e) {
                rollback(conn, e);
                throw e;
            }
        }
    }

    private boolean xuatBangExcel(Connection conn, File file, String tieuDe, List<String> cot,
                                  List<List<String>> rows, int userId, String doiTuong, int id, String lyDo)
            throws SQLException {
        if (file == null) throw new IllegalArgumentException("Chọn tệp Excel.");
        Path dich = file.toPath().toAbsolutePath().normalize();
        if (dich.getParent() == null) throw new IllegalArgumentException("Đường dẫn xuất không hợp lệ.");
        Path tam = null;
        try {
            tam = Files.createTempFile(dich.getParent(), ".bluemoon-", ".xlsx");
            if (!ExcelExporter.exportTable(tieuDe, cot, rows, tam.toFile())) {
                conn.rollback();
                return false;
            }
            auditLogService.log(conn, userId, AuditLogService.ACTION_EXPORT, doiTuong, id, null, null, lyDo);
            try {
                Files.move(tam, dich, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tam, dich, StandardCopyOption.REPLACE_EXISTING);
            }
            conn.commit();
            return true;
        } catch (IOException e) {
            conn.rollback();
            return false;
        } finally {
            if (tam != null) {
                try {
                    Files.deleteIfExists(tam);
                } catch (IOException e) {
                    tam.toFile().deleteOnExit();
                }
            }
        }
    }

    private List<List<String>> docNoiDungBienLai(Connection conn, int id, boolean khoa) throws SQLException {
        String sql = """
                SELECT n.ma_bien_lai, n.nguoi_nop, n.so_tien_nop, n.ngay_nop, n.hinh_thuc, n.trang_thai,
                       h.ma_can_ho, k.ten_khoan_thu, u.ho_ten
                FROM nop_tien n
                JOIN ho_khau h ON h.id = n.ho_khau_id
                JOIN khoan_thu k ON k.id = n.khoan_thu_id
                JOIN users u ON u.id = n.nguoi_thu_id
                WHERE n.id = ?
                """ + (khoa ? " FOR SHARE OF n" : "");
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Không tìm thấy biên lai.");
                if (!HOP_LE.equals(rs.getString("trang_thai"))) {
                    throw new IllegalStateException("Biên lai đã hủy. Chỉ in hoặc xuất biên lai hợp lệ.");
                }
                return List.of(
                        List.of("Mã biên lai", rs.getString("ma_bien_lai")),
                        List.of("Mã căn hộ", rs.getString("ma_can_ho")),
                        List.of("Khoản thu", rs.getString("ten_khoan_thu")),
                        List.of("Người nộp", rs.getString("nguoi_nop")),
                        List.of("Ngày nộp", NGAY.format(rs.getObject("ngay_nop", LocalDate.class))),
                        List.of("Hình thức", TIEN_MAT.equals(rs.getString("hinh_thuc")) ? "Tiền mặt" : "Chuyển khoản"),
                        List.of("Số tiền (VNĐ)", dinhDangTien(rs.getBigDecimal("so_tien_nop"))),
                        List.of("Người ghi nhận", rs.getString("ho_ten")));
            }
        }
    }

    private int requireCongNoUser() {
        User user = SessionManager.getCurrentUser();
        if (user == null || user.getId() <= 0 || !"HOAT_DONG".equals(user.getTrangThai())
                || !(AuthService.ROLE_THANH_VIEN_BQT.equalsIgnoreCase(user.getRole())
                || AuthService.ROLE_THU_QUY.equalsIgnoreCase(user.getRole())
                || AuthService.ROLE_TRUONG_BQT.equalsIgnoreCase(user.getRole()))) {
            throw new SecurityException("Bạn không có quyền xem hoặc xuất công nợ.");
        }
        return user.getId();
    }

    private int requireThuPhiUser() {
        User user = SessionManager.getCurrentUser();
        if (user == null || user.getId() <= 0 || !"HOAT_DONG".equals(user.getTrangThai())
                || !(AuthService.ROLE_THU_QUY.equalsIgnoreCase(user.getRole())
                || AuthService.ROLE_TRUONG_BQT.equalsIgnoreCase(user.getRole()))) {
            throw new SecurityException("Chỉ Thủ quỹ hoặc Trưởng BQT đang hoạt động được thu phí.");
        }
        return user.getId();
    }

    private void requireThuPhiUser(int userId) {
        if (requireThuPhiUser() != userId) throw new SecurityException("Thông tin người thực hiện không hợp lệ.");
    }

    private BigDecimal kiemTraSoTien(BigDecimal value) {
        if (value == null || value.signum() <= 0) throw new IllegalArgumentException("Số tiền nộp phải lớn hơn 0.");
        try {
            BigDecimal tien = value.setScale(2, RoundingMode.UNNECESSARY);
            if (tien.precision() > 15) throw new IllegalArgumentException("Số tiền nộp vượt giới hạn lưu trữ.");
            return tien;
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Số tiền chỉ được có tối đa hai chữ số thập phân.", e);
        }
    }

    private void kiemTraHoDangO(Connection conn, int hoKhauId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("""
                SELECT id FROM ho_khau WHERE id = ? AND trang_thai = 'DANG_O' FOR SHARE
                """)) {
            ps.setInt(1, hoKhauId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Chỉ ghi nhận khoản nộp của hộ đang ở.");
            }
        }
    }

    private void kiemTraDotTuNguyen(Connection conn, int id, LocalDate ngayNop, boolean xacNhanDaKetThuc)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("""
                SELECT ngay_hieu_luc, ngay_ket_thuc FROM khoan_thu
                WHERE id = ? AND loai_khoan_thu = 'TU_NGUYEN' AND trang_thai = 'DANG_AP_DUNG' FOR SHARE
                """)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || ngayNop.isBefore(rs.getObject("ngay_hieu_luc", LocalDate.class))) {
                    throw new IllegalArgumentException("Đợt đóng góp chưa mở hoặc không còn áp dụng.");
                }
                LocalDate ngayKetThuc = rs.getObject("ngay_ket_thuc", LocalDate.class);
                if (!xacNhanDaKetThuc && ngayKetThuc != null && ngayNop.isAfter(ngayKetThuc)) {
                    throw new IllegalStateException("Đợt đã kết thúc. Cần xác nhận trước khi ghi nhận.");
                }
            }
        }
    }

    private PhieuThu khoaPhieuThu(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COT_PHIEU + "\n" + """
                 FROM phieu_thu p JOIN khoan_thu k ON k.id = p.khoan_thu_id
                 WHERE p.id = ? AND k.loai_khoan_thu = 'BAT_BUOC' FOR UPDATE OF p
                 """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Không tìm thấy phiếu thu bắt buộc.");
                return mapPhieuThu(rs);
            }
        }
    }

    private void khoaThangBienLai(Connection conn, String thang) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT GET_LOCK(CONCAT(DATABASE(), ':BL:', ?), 10)")) {
            ps.setString(1, thang);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) != 1) {
                    throw new SQLException("Đang có phiên ghi nhận thu tiền. Hãy thử lại.");
                }
            }
        }
    }

    private String sinhMaBienLai(Connection conn, String thang) throws SQLException {
        String tienTo = "BL-" + thang + "-";
        try (PreparedStatement ps = conn.prepareStatement("""
                SELECT COALESCE(MAX(CAST(SUBSTRING(ma_bien_lai, 11) AS DECIMAL(20,0))), 0)
                FROM nop_tien WHERE ma_bien_lai LIKE ?
                  AND SUBSTRING(ma_bien_lai, 11) REGEXP '^[0-9]+$'
                """)) {
            ps.setString(1, tienTo + "%");
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Không xác định được số biên lai.");
                String so = rs.getBigDecimal(1).add(BigDecimal.ONE).toPlainString();
                String maBienLai = tienTo + "0".repeat(Math.max(0, 4 - so.length())) + so;
                if (maBienLai.length() > 30) throw new SQLException("Đã hết số biên lai của tháng.");
                return maBienLai;
            }
        }
    }

    private int themGiaoDich(Connection conn, String maBienLai, Integer phieuThuId, int hoKhauId,
                            int khoanThuId, BigDecimal soTien, LocalDate ngayNop, String nguoiNop,
                            String hinhThuc, int userId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("""
                INSERT INTO nop_tien(ma_bien_lai, phieu_thu_id, ho_khau_id, khoan_thu_id, nguoi_nop,
                                     so_tien_nop, ngay_nop, hinh_thuc, nguoi_thu_id, trang_thai)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'HOP_LE')
                """, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, maBienLai);
            ps.setObject(2, phieuThuId, Types.INTEGER);
            ps.setInt(3, hoKhauId);
            ps.setInt(4, khoanThuId);
            ps.setString(5, nguoiNop);
            ps.setBigDecimal(6, soTien);
            ps.setObject(7, ngayNop);
            ps.setString(8, hinhThuc);
            ps.setInt(9, userId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Không lấy được ID giao dịch.");
                return keys.getInt(1);
            }
        }
    }

    private void capNhatPhieuThu(Connection conn, PhieuThu phieu, BigDecimal daNop) throws SQLException {
        String trangThai = daNop.signum() == 0 ? "CHUA_NOP" : "NOP_MOT_PHAN";
        if (daNop.compareTo(phieu.getSoTienPhaiNop()) >= 0) trangThai = "DA_NOP";
        try (PreparedStatement ps = conn.prepareStatement("""
                UPDATE phieu_thu SET so_tien_da_nop = ?, trang_thai = ? WHERE id = ?
                """)) {
            ps.setBigDecimal(1, daNop);
            ps.setString(2, trangThai);
            ps.setInt(3, phieu.getId());
            ps.executeUpdate();
        }
    }

    private NopTien timGiaoDich(Connection conn, int id, boolean khoa) throws SQLException {
        String sql = "SELECT * FROM nop_tien WHERE id = ?" + (khoa ? " FOR UPDATE" : "");
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Không tìm thấy giao dịch.");
                return mapNopTien(rs);
            }
        }
    }

    private String jsonGiaoDich(Connection conn, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("""
                SELECT JSON_OBJECT('ma_bien_lai', ma_bien_lai, 'phieu_thu_id', phieu_thu_id,
                    'ho_khau_id', ho_khau_id, 'khoan_thu_id', khoan_thu_id, 'nguoi_nop', nguoi_nop,
                    'so_tien_nop', so_tien_nop, 'ngay_nop', ngay_nop, 'hinh_thuc', hinh_thuc,
                    'trang_thai', trang_thai, 'ly_do_dieu_chinh', ly_do_dieu_chinh)
                FROM nop_tien WHERE id = ?
                """)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Không đọc được dữ liệu giao dịch cho nhật ký.");
                return rs.getString(1);
            }
        }
    }

    private PhieuThu mapPhieuThu(ResultSet rs) throws SQLException {
        return new PhieuThu(rs.getInt("id"), rs.getInt("ky_thu_id"), rs.getInt("ho_khau_id"),
                rs.getInt("khoan_thu_id"), rs.getBigDecimal("don_gia_ap_dung"), rs.getBigDecimal("dien_tich_ap_dung"),
                rs.getBigDecimal("so_tien_phai_nop"), rs.getBigDecimal("so_tien_da_nop"), rs.getString("trang_thai"));
    }

    private NopTien mapNopTien(ResultSet rs) throws SQLException {
        return new NopTien(rs.getInt("id"), rs.getString("ma_bien_lai"), rs.getObject("phieu_thu_id", Integer.class),
                rs.getInt("ho_khau_id"), rs.getInt("khoan_thu_id"), rs.getString("nguoi_nop"),
                rs.getBigDecimal("so_tien_nop"), rs.getObject("ngay_nop", LocalDate.class), rs.getString("hinh_thuc"),
                rs.getInt("nguoi_thu_id"), rs.getString("trang_thai"), rs.getString("ly_do_dieu_chinh"),
                rs.getObject("created_at", LocalDateTime.class));
    }

    private String dinhDangTien(BigDecimal value) {
        return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(value);
    }

    private void rollback(Connection conn, Exception loi) {
        try {
            conn.rollback();
        } catch (SQLException e) {
            loi.addSuppressed(e);
        }
    }
}
