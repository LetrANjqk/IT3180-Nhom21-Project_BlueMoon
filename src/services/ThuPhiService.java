package services;

import models.CongNoItem;
import models.KhoanThu;
import models.NopTien;
import models.PhieuThu;
import utils.ExcelExporter;
import utils.MysqlConnection;
import utils.SessionManager;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

public class ThuPhiService {
    public static final String HINH_THUC_TIEN_MAT = "TIEN_MAT";
    public static final String HINH_THUC_CHUYEN_KHOAN = "CHUYEN_KHOAN";

    public static final String TRANG_THAI_HOP_LE = "HOP_LE";
    public static final String TRANG_THAI_DA_HUY = "DA_HUY";

    public static final String PHIEU_CHUA_NOP = "CHUA_NOP";
    public static final String PHIEU_NOP_MOT_PHAN = "NOP_MOT_PHAN";
    public static final String PHIEU_DA_NOP = "DA_NOP";

    public static final String LOAI_BAT_BUOC = "BAT_BUOC";
    public static final String LOAI_TU_NGUYEN = "TU_NGUYEN";

    private final AuditLogService auditLogService;

    public ThuPhiService() {
        this(new AuditLogService());
    }

    public ThuPhiService(AuditLogService auditLogService) {
        this.auditLogService = auditLogService != null ? auditLogService : new AuditLogService();
    }

    public List<PhieuThu> getPhieuThuCanThu(int hoKhauId) throws SQLException {
        String sql = "SELECT id, ky_thu_id, ho_khau_id, khoan_thu_id, don_gia_ap_dung, dien_tich_ap_dung, "
                + "so_tien_phai_nop, so_tien_da_nop, trang_thai FROM phieu_thu "
                + "WHERE ho_khau_id = ? AND trang_thai IN ('CHUA_NOP', 'NOP_MOT_PHAN') "
                + "ORDER BY ky_thu_id, id";
        List<PhieuThu> result = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, hoKhauId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapPhieuThu(rs));
                }
            }
        }
        return result;
    }

    public List<KhoanThu> getDotTuNguyenDangMo(int hoKhauId) throws SQLException {
        String sql = "SELECT id, ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, don_gia, "
                + "ngay_hieu_luc, ngay_ket_thuc, trang_thai, mo_ta, created_at "
                + "FROM khoan_thu WHERE loai_khoan_thu = 'TU_NGUYEN' AND trang_thai = 'DANG_AP_DUNG' "
                + "AND ngay_hieu_luc <= ? AND (ngay_ket_thuc IS NULL OR ngay_ket_thuc >= ?) "
                + "ORDER BY ngay_hieu_luc, ten_khoan_thu";
        LocalDate homNay = LocalDate.now();
        List<KhoanThu> result = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, java.sql.Date.valueOf(homNay));
            ps.setDate(2, java.sql.Date.valueOf(homNay));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapKhoanThu(rs));
                }
            }
        }
        return result;
    }

    public List<CongNoItem> getCongNo(Integer kyThuId, Integer khoanThuId, String trangThai) throws SQLException {
        String tt = trangThai != null ? trangThai.trim() : "";
        if (!tt.isEmpty() && !PHIEU_CHUA_NOP.equals(tt) && !PHIEU_NOP_MOT_PHAN.equals(tt)) {
            throw new IllegalArgumentException("Trạng thái công nợ không hợp lệ: " + trangThai);
        }

        StringBuilder sql = new StringBuilder(
                "SELECT h.ma_can_ho, h.ten_chu_ho, h.so_dien_thoai, kt.ten_khoan_thu, "
                        + "p.so_tien_phai_nop, p.so_tien_da_nop, kh.han_nop "
                        + "FROM phieu_thu p "
                        + "JOIN ho_khau h ON h.id = p.ho_khau_id "
                        + "JOIN khoan_thu kt ON kt.id = p.khoan_thu_id "
                        + "JOIN ky_thu kh ON kh.id = p.ky_thu_id "
                        + "WHERE p.so_tien_da_nop < p.so_tien_phai_nop "
                        + "AND p.trang_thai IN ('CHUA_NOP', 'NOP_MOT_PHAN') "
                        + "AND kt.loai_khoan_thu = 'BAT_BUOC'");
        List<Object> params = new ArrayList<>();
        if (kyThuId != null) {
            sql.append(" AND p.ky_thu_id = ?");
            params.add(kyThuId);
        }
        if (khoanThuId != null) {
            sql.append(" AND p.khoan_thu_id = ?");
            params.add(khoanThuId);
        }
        if (!tt.isEmpty()) {
            sql.append(" AND p.trang_thai = ?");
            params.add(tt);
        }
        sql.append(" ORDER BY h.ma_can_ho, kt.ten_khoan_thu");

        List<CongNoItem> result = new ArrayList<>();
        LocalDate homNay = LocalDate.now();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal phaiNop = rs.getBigDecimal("so_tien_phai_nop");
                    BigDecimal daNop = rs.getBigDecimal("so_tien_da_nop");
                    if (phaiNop == null) {
                        phaiNop = BigDecimal.ZERO;
                    }
                    if (daNop == null) {
                        daNop = BigDecimal.ZERO;
                    }
                    BigDecimal conThieu = phaiNop.subtract(daNop);
                    if (conThieu.compareTo(BigDecimal.ZERO) < 0) {
                        conThieu = BigDecimal.ZERO;
                    }
                    long soNgayQuaHan = 0;
                    java.sql.Date hanNop = rs.getDate("han_nop");
                    if (hanNop != null) {
                        LocalDate han = hanNop.toLocalDate();
                        if (homNay.isAfter(han)) {
                            soNgayQuaHan = ChronoUnit.DAYS.between(han, homNay);
                        }
                    }
                    result.add(new CongNoItem(
                            rs.getString("ma_can_ho"),
                            rs.getString("ten_chu_ho"),
                            rs.getString("so_dien_thoai"),
                            rs.getString("ten_khoan_thu"),
                            phaiNop,
                            daNop,
                            conThieu,
                            soNgayQuaHan
                    ));
                }
            }
        }
        return result;
    }

    public NopTien recordPayment(Integer phieuThuId, int hoKhauId, int khoanThuId, BigDecimal soTienNop,
                                 LocalDate ngayNop, String nguoiNop, String hinhThuc, int userId) throws SQLException {
        if (soTienNop == null || soTienNop.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Số tiền nộp phải lớn hơn 0.");
        }
        if (ngayNop == null) {
            throw new IllegalArgumentException("Ngày nộp không được để trống.");
        }
        String nguoi = nguoiNop != null ? nguoiNop.trim() : "";
        if (nguoi.isEmpty()) {
            throw new IllegalArgumentException("Người nộp không được để trống.");
        }
        if (nguoi.length() > 100) {
            throw new IllegalArgumentException("Người nộp tối đa 100 ký tự.");
        }
        String ht = hinhThuc != null ? hinhThuc.trim().toUpperCase(Locale.ROOT) : "";
        if (ht.isEmpty()) {
            ht = HINH_THUC_TIEN_MAT;
        }
        if (!HINH_THUC_TIEN_MAT.equals(ht) && !HINH_THUC_CHUYEN_KHOAN.equals(ht)) {
            throw new IllegalArgumentException("Hình thức nộp không hợp lệ: " + hinhThuc);
        }

        try (Connection conn = MysqlConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                BigDecimal soTienPhaiNop = null;
                BigDecimal soTienDaNop = null;
                if (phieuThuId != null) {
                    String sql = "SELECT id, ho_khau_id, khoan_thu_id, so_tien_phai_nop, so_tien_da_nop, trang_thai "
                            + "FROM phieu_thu WHERE id = ? FOR UPDATE";
                    try (PreparedStatement ps = conn.prepareStatement(sql)) {
                        ps.setInt(1, phieuThuId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                throw new NoSuchElementException("Không tìm thấy phiếu thu có id = " + phieuThuId);
                            }
                            if (rs.getInt("ho_khau_id") != hoKhauId || rs.getInt("khoan_thu_id") != khoanThuId) {
                                throw new IllegalArgumentException("Phiếu thu không khớp với hộ khẩu hoặc khoản thu đã chọn.");
                            }
                            soTienPhaiNop = rs.getBigDecimal("so_tien_phai_nop");
                            soTienDaNop = rs.getBigDecimal("so_tien_da_nop");
                            String trangThaiPhieu = rs.getString("trang_thai");
                            if (PHIEU_DA_NOP.equals(trangThaiPhieu)) {
                                throw new IllegalStateException("Khoản thu này đã được nộp đủ.");
                            }
                        }
                    }
                    if (soTienPhaiNop == null) {
                        soTienPhaiNop = BigDecimal.ZERO;
                    }
                    if (soTienDaNop == null) {
                        soTienDaNop = BigDecimal.ZERO;
                    }
                    BigDecimal conThieu = soTienPhaiNop.subtract(soTienDaNop);
                    if (conThieu.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new IllegalStateException("Khoản thu này đã được nộp đủ.");
                    }
                    if (soTienNop.compareTo(conThieu) > 0) {
                        throw new IllegalArgumentException("Số tiền vượt quá số còn thiếu: " + formatTien(conThieu) + " VNĐ.");
                    }
                } else {
                    try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM ho_khau WHERE id = ?")) {
                        ps.setInt(1, hoKhauId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                throw new NoSuchElementException("Không tìm thấy hộ khẩu có id = " + hoKhauId);
                            }
                        }
                    }
                    try (PreparedStatement ps = conn.prepareStatement("SELECT loai_khoan_thu FROM khoan_thu WHERE id = ?")) {
                        ps.setInt(1, khoanThuId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                throw new NoSuchElementException("Không tìm thấy khoản thu có id = " + khoanThuId);
                            }
                            if (!LOAI_TU_NGUYEN.equalsIgnoreCase(rs.getString("loai_khoan_thu"))) {
                                throw new IllegalArgumentException(
                                        "Chỉ khoản đóng góp tự nguyện mới được ghi nhận không gắn phiếu thu.");
                            }
                        }
                    }
                }

                String maBienLai = generateReceiptNumber(conn, ngayNop);
                int nopTienId;
                String insert = "INSERT INTO nop_tien (ma_bien_lai, phieu_thu_id, ho_khau_id, khoan_thu_id, "
                        + "nguoi_nop, so_tien_nop, ngay_nop, hinh_thuc, nguoi_thu_id, trang_thai) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'HOP_LE')";
                try (PreparedStatement ps = conn.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, maBienLai);
                    if (phieuThuId != null) {
                        ps.setInt(2, phieuThuId);
                    } else {
                        ps.setNull(2, Types.INTEGER);
                    }
                    ps.setInt(3, hoKhauId);
                    ps.setInt(4, khoanThuId);
                    ps.setString(5, nguoi);
                    ps.setBigDecimal(6, soTienNop);
                    ps.setDate(7, java.sql.Date.valueOf(ngayNop));
                    ps.setString(8, ht);
                    ps.setInt(9, userId);
                    ps.executeUpdate();
                    nopTienId = layKhoaTuSinh(ps);
                }

                if (phieuThuId != null) {
                    BigDecimal daNopMoi = soTienDaNop.add(soTienNop);
                    String trangThaiMoi = daNopMoi.compareTo(soTienPhaiNop) >= 0 ? PHIEU_DA_NOP : PHIEU_NOP_MOT_PHAN;
                    String update = "UPDATE phieu_thu SET so_tien_da_nop = ?, trang_thai = ? WHERE id = ?";
                    try (PreparedStatement ps = conn.prepareStatement(update)) {
                        ps.setBigDecimal(1, daNopMoi);
                        ps.setString(2, trangThaiMoi);
                        ps.setInt(3, phieuThuId);
                        ps.executeUpdate();
                    }
                }

                NopTien nopTien = new NopTien(nopTienId, maBienLai, phieuThuId, hoKhauId, khoanThuId, nguoi,
                        soTienNop, ngayNop, ht, userId, TRANG_THAI_HOP_LE, null, LocalDateTime.now());
                String json = String.format(Locale.ROOT,
                        "{\"id\":%d,\"ma_bien_lai\":\"%s\",\"phieu_thu_id\":%s,\"ho_khau_id\":%d,"
                                + "\"khoan_thu_id\":%d,\"nguoi_nop\":\"%s\",\"so_tien_nop\":%s,"
                                + "\"ngay_nop\":\"%s\",\"hinh_thuc\":\"%s\",\"trang_thai\":\"HOP_LE\"}",
                        nopTienId, escapeJson(maBienLai),
                        phieuThuId != null ? phieuThuId.toString() : "null",
                        hoKhauId, khoanThuId, escapeJson(nguoi), soTienNop.toPlainString(),
                        ngayNop.toString(), ht);
                auditLogService.log(conn, userId, AuditLogService.ACTION_CREATE, "nop_tien", nopTienId, null, json, null);
                conn.commit();
                return nopTien;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(conn);
                throw e;
            } finally {
                resetAutoCommit(conn);
            }
        }
    }

    public String generateReceiptNumber(LocalDate ngayNop) throws SQLException {
        if (ngayNop == null) {
            throw new IllegalArgumentException("Ngày nộp không được để trống.");
        }
        try (Connection conn = MysqlConnection.getConnection()) {
            return generateReceiptNumber(conn, ngayNop);
        }
    }

    public void cancelPayment(int nopTienId, String lyDo, int userId) throws SQLException {
        String lyDoTrim = lyDo != null ? lyDo.trim() : "";
        if (lyDoTrim.isEmpty()) {
            throw new IllegalArgumentException("Lý do hủy không được để trống.");
        }
        try (Connection conn = MysqlConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String maBienLai;
                BigDecimal soTienNop;
                Integer phieuThuId;
                String trangThai;
                String select = "SELECT ma_bien_lai, phieu_thu_id, so_tien_nop, trang_thai "
                        + "FROM nop_tien WHERE id = ? FOR UPDATE";
                try (PreparedStatement ps = conn.prepareStatement(select)) {
                    ps.setInt(1, nopTienId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new NoSuchElementException("Không tìm thấy giao dịch nộp tiền có id = " + nopTienId);
                        }
                        maBienLai = rs.getString("ma_bien_lai");
                        int pid = rs.getInt("phieu_thu_id");
                        phieuThuId = rs.wasNull() ? null : pid;
                        soTienNop = rs.getBigDecimal("so_tien_nop");
                        trangThai = rs.getString("trang_thai");
                    }
                }
                if (TRANG_THAI_DA_HUY.equals(trangThai)) {
                    throw new IllegalStateException("Giao dịch này đã được hủy trước đó.");
                }

                String updateNop = "UPDATE nop_tien SET trang_thai = 'DA_HUY', ly_do_dieu_chinh = ? WHERE id = ?";
                try (PreparedStatement ps = conn.prepareStatement(updateNop)) {
                    ps.setString(1, lyDoTrim);
                    ps.setInt(2, nopTienId);
                    ps.executeUpdate();
                }

                if (phieuThuId != null) {
                    BigDecimal phaiNop;
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT so_tien_phai_nop FROM phieu_thu WHERE id = ? FOR UPDATE")) {
                        ps.setInt(1, phieuThuId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                throw new NoSuchElementException("Không tìm thấy phiếu thu có id = " + phieuThuId);
                            }
                            phaiNop = rs.getBigDecimal("so_tien_phai_nop");
                            if (phaiNop == null) {
                                phaiNop = BigDecimal.ZERO;
                            }
                        }
                    }

                    BigDecimal daNopMoi = BigDecimal.ZERO;
                    String sqlSum = "SELECT COALESCE(SUM(so_tien_nop), 0) FROM nop_tien "
                            + "WHERE phieu_thu_id = ? AND trang_thai = 'HOP_LE'";
                    try (PreparedStatement ps = conn.prepareStatement(sqlSum)) {
                        ps.setInt(1, phieuThuId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                daNopMoi = rs.getBigDecimal(1);
                                if (daNopMoi == null) {
                                    daNopMoi = BigDecimal.ZERO;
                                }
                            }
                        }
                    }

                    String trangThaiPhieu;
                    if (daNopMoi.compareTo(BigDecimal.ZERO) <= 0) {
                        trangThaiPhieu = PHIEU_CHUA_NOP;
                    } else if (daNopMoi.compareTo(phaiNop) < 0) {
                        trangThaiPhieu = PHIEU_NOP_MOT_PHAN;
                    } else {
                        trangThaiPhieu = PHIEU_DA_NOP;
                    }
                    String updatePhieu = "UPDATE phieu_thu SET so_tien_da_nop = ?, trang_thai = ? WHERE id = ?";
                    try (PreparedStatement ps = conn.prepareStatement(updatePhieu)) {
                        ps.setBigDecimal(1, daNopMoi);
                        ps.setString(2, trangThaiPhieu);
                        ps.setInt(3, phieuThuId);
                        ps.executeUpdate();
                    }
                }

                String truoc = String.format(Locale.ROOT,
                        "{\"ma_bien_lai\":\"%s\",\"so_tien_nop\":%s,\"trang_thai\":\"HOP_LE\"}",
                        escapeJson(maBienLai), soTienNop != null ? soTienNop.toPlainString() : "0");
                String sau = String.format(Locale.ROOT,
                        "{\"ma_bien_lai\":\"%s\",\"trang_thai\":\"DA_HUY\"}",
                        escapeJson(maBienLai));
                auditLogService.log(conn, userId, AuditLogService.ACTION_CANCEL,
                        "nop_tien", nopTienId, truoc, sau, lyDoTrim);
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(conn);
                throw e;
            } finally {
                resetAutoCommit(conn);
            }
        }
    }

    public boolean xuatExcelCongNo(List<CongNoItem> rows, File outputFile) throws SQLException {
        if (outputFile == null) {
            throw new IllegalArgumentException("Tệp xuất không được để trống.");
        }
        List<String> headers = new ArrayList<>();
        headers.add("Mã căn hộ");
        headers.add("Chủ hộ");
        headers.add("Số điện thoại");
        headers.add("Khoản thu");
        headers.add("Phải nộp (VNĐ)");
        headers.add("Đã nộp (VNĐ)");
        headers.add("Còn thiếu (VNĐ)");
        headers.add("Số ngày quá hạn");

        List<List<String>> data = new ArrayList<>();
        if (rows != null) {
            for (CongNoItem item : rows) {
                if (item == null) {
                    continue;
                }
                List<String> row = new ArrayList<>();
                row.add(item.getMaCanHo() != null ? item.getMaCanHo() : "");
                row.add(item.getTenChuHo() != null ? item.getTenChuHo() : "");
                row.add(item.getSoDienThoai() != null ? item.getSoDienThoai() : "");
                row.add(item.getTenKhoanThu() != null ? item.getTenKhoanThu() : "");
                row.add(formatTien(item.getSoTienPhaiNop()));
                row.add(formatTien(item.getSoTienDaNop()));
                row.add(formatTien(item.getSoTienConThieu()));
                row.add(String.valueOf(item.getSoNgayQuaHan()));
                data.add(row);
            }
        }

        boolean ok = ExcelExporter.exportTable("Danh sách công nợ", headers, data, outputFile);
        if (ok) {
            int actorId = resolveActorUserId();
            auditLogService.log(actorId, AuditLogService.ACTION_EXPORT, "phieu_thu", null, null,
                    "{\"so_dong\":" + data.size() + "}", null);
        }
        return ok;
    }

    private String generateReceiptNumber(Connection conn, LocalDate ngayNop) throws SQLException {
        String prefix = String.format("BL-%04d%02d-", ngayNop.getYear(), ngayNop.getMonthValue());
        String sql = "SELECT MAX(CAST(SUBSTRING(ma_bien_lai, ?) AS UNSIGNED)) FROM nop_tien "
                + "WHERE ma_bien_lai LIKE ?";
        int next = 1;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, prefix.length() + 1);
            ps.setString(2, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    long max = rs.getLong(1);
                    if (!rs.wasNull()) {
                        next = (int) (max + 1);
                    }
                }
            }
        }
        return String.format("%s%04d", prefix, next);
    }

    private int layKhoaTuSinh(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (keys.next()) {
                return keys.getInt(1);
            }
        }
        throw new SQLException("Không lấy được khóa tự sinh.");
    }

    private PhieuThu mapPhieuThu(ResultSet rs) throws SQLException {
        PhieuThu pt = new PhieuThu();
        pt.setId(rs.getInt("id"));
        pt.setKyThuId(rs.getInt("ky_thu_id"));
        pt.setHoKhauId(rs.getInt("ho_khau_id"));
        pt.setKhoanThuId(rs.getInt("khoan_thu_id"));
        pt.setDonGiaApDung(rs.getBigDecimal("don_gia_ap_dung"));
        pt.setDienTichApDung(rs.getBigDecimal("dien_tich_ap_dung"));
        pt.setSoTienPhaiNop(rs.getBigDecimal("so_tien_phai_nop"));
        pt.setSoTienDaNop(rs.getBigDecimal("so_tien_da_nop"));
        pt.setTrangThai(rs.getString("trang_thai"));
        return pt;
    }

    private KhoanThu mapKhoanThu(ResultSet rs) throws SQLException {
        KhoanThu kt = new KhoanThu();
        kt.setId(rs.getInt("id"));
        kt.setMaKhoanThu(rs.getString("ma_khoan_thu"));
        kt.setTenKhoanThu(rs.getString("ten_khoan_thu"));
        kt.setLoaiKhoanThu(rs.getString("loai_khoan_thu"));
        kt.setDonGia(rs.getBigDecimal("don_gia"));
        java.sql.Date ngayHieuLuc = rs.getDate("ngay_hieu_luc");
        if (ngayHieuLuc != null) {
            kt.setNgayHieuLuc(ngayHieuLuc.toLocalDate());
        }
        java.sql.Date ngayKetThuc = rs.getDate("ngay_ket_thuc");
        if (ngayKetThuc != null) {
            kt.setNgayKetThuc(ngayKetThuc.toLocalDate());
        }
        kt.setTrangThai(rs.getString("trang_thai"));
        kt.setMoTa(rs.getString("mo_ta"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            kt.setCreatedAt(createdAt.toLocalDateTime());
        }
        return kt;
    }

    private int resolveActorUserId() {
        if (SessionManager.getCurrentUser() != null) {
            return SessionManager.getCurrentUserId();
        }
        String sql = "SELECT id FROM users WHERE role = 'TRUONG_BQT' AND trang_thai = 'HOAT_DONG' ORDER BY id LIMIT 1";
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException ignored) {
        }
        return 1;
    }

    private String formatTien(BigDecimal value) {
        BigDecimal v = value != null ? value : BigDecimal.ZERO;
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.US);
        symbols.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,##0", symbols);
        df.setRoundingMode(RoundingMode.HALF_UP);
        return df.format(v);
    }

    private static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
        }
    }

    private void resetAutoCommit(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException ignored) {
            }
        }
    }
}
