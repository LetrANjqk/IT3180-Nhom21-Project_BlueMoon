package services;

import models.KhoanThu;
import models.KyThu;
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
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

public class KhoanThuService {
    public static final String LOAI_BAT_BUOC = "BAT_BUOC";
    public static final String LOAI_TU_NGUYEN = "TU_NGUYEN";
    public static final String TRANG_THAI_DANG_AP_DUNG = "DANG_AP_DUNG";
    public static final String TRANG_THAI_NGUNG_AP_DUNG = "NGUNG_AP_DUNG";
    public static final String PHIEU_CHUA_NOP = "CHUA_NOP";

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AuditLogService auditLogService;

    public KhoanThuService() {
        this(new AuditLogService());
    }

    public KhoanThuService(AuditLogService auditLogService) {
        this.auditLogService = auditLogService != null ? auditLogService : new AuditLogService();
    }

    public List<KhoanThu> getAllKhoanThu() throws SQLException {
        String sql = "SELECT id, ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, don_gia, "
                + "ngay_hieu_luc, ngay_ket_thuc, trang_thai, mo_ta, created_at "
                + "FROM khoan_thu ORDER BY ten_khoan_thu";
        List<KhoanThu> result = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(mapKhoanThu(rs));
            }
        }
        return result;
    }

    public KhoanThu getKhoanThuById(int id) throws SQLException {
        String sql = "SELECT id, ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, don_gia, "
                + "ngay_hieu_luc, ngay_ket_thuc, trang_thai, mo_ta, created_at "
                + "FROM khoan_thu WHERE id = ?";
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapKhoanThu(rs);
                }
            }
        }
        throw new NoSuchElementException("Không tìm thấy khoản thu có id = " + id);
    }

    public int createKhoanThuBatBuoc(KhoanThu kt, int userId) throws SQLException {
        if (kt == null) {
            throw new IllegalArgumentException("Thông tin khoản thu không được để trống.");
        }
        String ten = kt.getTenKhoanThu() != null ? kt.getTenKhoanThu().trim() : "";
        if (ten.isEmpty()) {
            throw new IllegalArgumentException("Tên khoản thu không được để trống.");
        }
        if (ten.length() > 100) {
            throw new IllegalArgumentException("Tên khoản thu tối đa 100 ký tự.");
        }
        BigDecimal donGia = kt.getDonGia();
        if (donGia == null || donGia.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Đơn giá khoản thu bắt buộc phải lớn hơn 0.");
        }
        LocalDate ngayHieuLuc = kt.getNgayHieuLuc();
        if (ngayHieuLuc == null) {
            throw new IllegalArgumentException("Ngày hiệu lực không được để trống.");
        }
        if (kt.getNgayKetThuc() != null && kt.getNgayKetThuc().isBefore(ngayHieuLuc)) {
            throw new IllegalArgumentException("Ngày kết thúc phải lớn hơn hoặc bằng ngày hiệu lực.");
        }
        String maInput = kt.getMaKhoanThu() != null ? kt.getMaKhoanThu().trim() : "";
        if (maInput.length() > 20) {
            throw new IllegalArgumentException("Mã khoản thu tối đa 20 ký tự.");
        }

        try (Connection conn = MysqlConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (tenDaTonTai(conn, ten, null)) {
                    throw new IllegalStateException("Tên khoản thu đã tồn tại: " + ten);
                }
                String ma;
                if (maInput.isEmpty()) {
                    ma = sinhMaKhoanThu(conn, "KT");
                } else {
                    if (maDaTonTai(conn, maInput, null)) {
                        throw new IllegalStateException("Mã khoản thu đã tồn tại: " + maInput);
                    }
                    ma = maInput;
                }

                String sql = "INSERT INTO khoan_thu (ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, don_gia, "
                        + "ngay_hieu_luc, ngay_ket_thuc, trang_thai, mo_ta) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                int id;
                try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, ma);
                    ps.setString(2, ten);
                    ps.setString(3, LOAI_BAT_BUOC);
                    ps.setBigDecimal(4, donGia);
                    ps.setDate(5, java.sql.Date.valueOf(ngayHieuLuc));
                    if (kt.getNgayKetThuc() != null) {
                        ps.setDate(6, java.sql.Date.valueOf(kt.getNgayKetThuc()));
                    } else {
                        ps.setNull(6, Types.DATE);
                    }
                    ps.setString(7, TRANG_THAI_DANG_AP_DUNG);
                    String moTa = kt.getMoTa() != null ? kt.getMoTa().trim() : "";
                    if (moTa.isEmpty()) {
                        ps.setNull(8, Types.VARCHAR);
                    } else {
                        ps.setString(8, moTa);
                    }
                    ps.executeUpdate();
                    id = layKhoaTuSinh(ps);
                }

                kt.setId(id);
                kt.setMaKhoanThu(ma);
                kt.setTenKhoanThu(ten);
                kt.setLoaiKhoanThu(LOAI_BAT_BUOC);
                kt.setTrangThai(TRANG_THAI_DANG_AP_DUNG);
                auditLogService.log(conn, userId, AuditLogService.ACTION_CREATE, "khoan_thu", id, null, toJson(kt), null);
                conn.commit();
                return id;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(conn);
                if (e instanceof SQLIntegrityConstraintViolationException) {
                    throw new IllegalStateException("Tên hoặc mã khoản thu đã tồn tại.", e);
                }
                throw e;
            } finally {
                resetAutoCommit(conn);
            }
        }
    }

    public void updateDonGia(int id, BigDecimal donGiaMoi, LocalDate ngayHieuLuc, int userId) throws SQLException {
        if (donGiaMoi == null || donGiaMoi.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Đơn giá mới phải lớn hơn 0.");
        }
        if (ngayHieuLuc == null) {
            throw new IllegalArgumentException("Ngày hiệu lực không được để trống.");
        }
        try (Connection conn = MysqlConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                KhoanThu cu = timKhoanThuForUpdate(conn, id);
                if (cu == null) {
                    throw new NoSuchElementException("Không tìm thấy khoản thu có id = " + id);
                }
                String sql = "UPDATE khoan_thu SET don_gia = ?, ngay_hieu_luc = ? WHERE id = ?";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setBigDecimal(1, donGiaMoi);
                    ps.setDate(2, java.sql.Date.valueOf(ngayHieuLuc));
                    ps.setInt(3, id);
                    ps.executeUpdate();
                }
                String truoc = String.format(Locale.ROOT,
                        "{\"id\":%d,\"ma_khoan_thu\":\"%s\",\"don_gia\":%s,\"ngay_hieu_luc\":\"%s\"}",
                        cu.getId(), escapeJson(cu.getMaKhoanThu()),
                        cu.getDonGia() != null ? cu.getDonGia().toPlainString() : "0",
                        cu.getNgayHieuLuc() != null ? cu.getNgayHieuLuc().toString() : "");
                String sau = String.format(Locale.ROOT,
                        "{\"id\":%d,\"ma_khoan_thu\":\"%s\",\"don_gia\":%s,\"ngay_hieu_luc\":\"%s\"}",
                        cu.getId(), escapeJson(cu.getMaKhoanThu()),
                        donGiaMoi.toPlainString(), ngayHieuLuc.toString());
                auditLogService.log(conn, userId, AuditLogService.ACTION_UPDATE, "khoan_thu", id, truoc, sau, null);
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(conn);
                throw e;
            } finally {
                resetAutoCommit(conn);
            }
        }
    }

    public int createDotTuNguyen(KhoanThu dot, int userId) throws SQLException {
        if (dot == null) {
            throw new IllegalArgumentException("Thông tin đợt đóng góp không được để trống.");
        }
        String ten = dot.getTenKhoanThu() != null ? dot.getTenKhoanThu().trim() : "";
        if (ten.isEmpty()) {
            throw new IllegalArgumentException("Tên quỹ/đợt đóng góp không được để trống.");
        }
        if (ten.length() > 100) {
            throw new IllegalArgumentException("Tên quỹ/đợt đóng góp tối đa 100 ký tự.");
        }
        LocalDate ngayHieuLuc = dot.getNgayHieuLuc();
        LocalDate ngayKetThuc = dot.getNgayKetThuc();
        if (ngayHieuLuc == null) {
            throw new IllegalArgumentException("Ngày bắt đầu áp dụng không được để trống.");
        }
        if (ngayKetThuc == null) {
            throw new IllegalArgumentException("Ngày kết thúc không được để trống.");
        }
        if (ngayKetThuc.isBefore(ngayHieuLuc)) {
            throw new IllegalArgumentException("Ngày kết thúc phải lớn hơn hoặc bằng ngày hiệu lực.");
        }
        String maInput = dot.getMaKhoanThu() != null ? dot.getMaKhoanThu().trim() : "";
        if (maInput.length() > 20) {
            throw new IllegalArgumentException("Mã khoản thu tối đa 20 ký tự.");
        }

        try (Connection conn = MysqlConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (tenDaTonTai(conn, ten, null)) {
                    throw new IllegalStateException("Tên khoản thu đã tồn tại: " + ten);
                }
                String ma;
                if (maInput.isEmpty()) {
                    ma = sinhMaKhoanThu(conn, "TN");
                } else {
                    if (maDaTonTai(conn, maInput, null)) {
                        throw new IllegalStateException("Mã khoản thu đã tồn tại: " + maInput);
                    }
                    ma = maInput;
                }

                String sql = "INSERT INTO khoan_thu (ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, don_gia, "
                        + "ngay_hieu_luc, ngay_ket_thuc, trang_thai, mo_ta) VALUES (?, ?, ?, 0, ?, ?, ?, ?)";
                int id;
                try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, ma);
                    ps.setString(2, ten);
                    ps.setString(3, LOAI_TU_NGUYEN);
                    ps.setDate(4, java.sql.Date.valueOf(ngayHieuLuc));
                    ps.setDate(5, java.sql.Date.valueOf(ngayKetThuc));
                    ps.setString(6, TRANG_THAI_DANG_AP_DUNG);
                    String moTa = dot.getMoTa() != null ? dot.getMoTa().trim() : "";
                    if (moTa.isEmpty()) {
                        ps.setNull(7, Types.VARCHAR);
                    } else {
                        ps.setString(7, moTa);
                    }
                    ps.executeUpdate();
                    id = layKhoaTuSinh(ps);
                }

                dot.setId(id);
                dot.setMaKhoanThu(ma);
                dot.setTenKhoanThu(ten);
                dot.setLoaiKhoanThu(LOAI_TU_NGUYEN);
                dot.setDonGia(BigDecimal.ZERO);
                dot.setTrangThai(TRANG_THAI_DANG_AP_DUNG);
                auditLogService.log(conn, userId, AuditLogService.ACTION_CREATE, "khoan_thu", id, null, toJson(dot), null);
                conn.commit();
                return id;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(conn);
                if (e instanceof SQLIntegrityConstraintViolationException) {
                    throw new IllegalStateException("Tên hoặc mã khoản thu đã tồn tại.", e);
                }
                throw e;
            } finally {
                resetAutoCommit(conn);
            }
        }
    }

    public KyThu lapKyThu(int thang, int nam, LocalDate hanNop, String ghiChu, int userId) throws SQLException {
        if (thang < 1 || thang > 12) {
            throw new IllegalArgumentException("Tháng phải nằm trong khoảng 1 đến 12.");
        }
        if (nam < 2000) {
            throw new IllegalArgumentException("Năm phải lớn hơn hoặc bằng 2000.");
        }
        if (hanNop == null) {
            throw new IllegalArgumentException("Hạn nộp không được để trống.");
        }
        try (Connection conn = MysqlConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String checkSql = "SELECT id FROM ky_thu WHERE thang = ? AND nam = ? LIMIT 1 FOR UPDATE";
                try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
                    ps.setInt(1, thang);
                    ps.setInt(2, nam);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            throw new IllegalStateException("Kỳ thu tháng này đã tồn tại");
                        }
                    }
                }

                List<Object[]> danhSachHo = new ArrayList<>();
                String sqlHo = "SELECT id, dien_tich FROM ho_khau WHERE trang_thai = 'DANG_O' ORDER BY id";
                try (PreparedStatement ps = conn.prepareStatement(sqlHo);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        BigDecimal dienTich = rs.getBigDecimal("dien_tich");
                        if (dienTich == null || dienTich.compareTo(BigDecimal.ZERO) <= 0) {
                            continue;
                        }
                        danhSachHo.add(new Object[]{rs.getInt("id"), dienTich});
                    }
                }

                List<Object[]> danhSachKhoanThu = new ArrayList<>();
                String sqlKhoanThu = "SELECT id, don_gia FROM khoan_thu "
                        + "WHERE loai_khoan_thu = 'BAT_BUOC' AND trang_thai = 'DANG_AP_DUNG' ORDER BY id";
                try (PreparedStatement ps = conn.prepareStatement(sqlKhoanThu);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        BigDecimal donGia = rs.getBigDecimal("don_gia");
                        if (donGia == null) {
                            donGia = BigDecimal.ZERO;
                        }
                        danhSachKhoanThu.add(new Object[]{rs.getInt("id"), donGia});
                    }
                }

                LocalDate ngayLap = LocalDate.now();
                int kyThuId;
                String insertKyThu = "INSERT INTO ky_thu (thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu) "
                        + "VALUES (?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(insertKyThu, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, thang);
                    ps.setInt(2, nam);
                    ps.setDate(3, java.sql.Date.valueOf(hanNop));
                    ps.setDate(4, java.sql.Date.valueOf(ngayLap));
                    ps.setInt(5, userId);
                    String gc = ghiChu != null ? ghiChu.trim() : "";
                    if (gc.isEmpty()) {
                        ps.setNull(6, Types.VARCHAR);
                    } else {
                        ps.setString(6, gc);
                    }
                    ps.executeUpdate();
                    kyThuId = layKhoaTuSinh(ps);
                }

                int soPhieuThu = 0;
                if (!danhSachHo.isEmpty() && !danhSachKhoanThu.isEmpty()) {
                    String insertPhieu = "INSERT INTO phieu_thu (ky_thu_id, ho_khau_id, khoan_thu_id, "
                            + "don_gia_ap_dung, dien_tich_ap_dung, so_tien_phai_nop, so_tien_da_nop, trang_thai) "
                            + "VALUES (?, ?, ?, ?, ?, ?, 0, 'CHUA_NOP')";
                    try (PreparedStatement ps = conn.prepareStatement(insertPhieu)) {
                        for (Object[] ho : danhSachHo) {
                            int hoKhauId = (Integer) ho[0];
                            BigDecimal dienTich = (BigDecimal) ho[1];
                            for (Object[] kt : danhSachKhoanThu) {
                                int khoanThuId = (Integer) kt[0];
                                BigDecimal donGia = (BigDecimal) kt[1];
                                BigDecimal soTien = tinhPhi(donGia, dienTich);
                                ps.setInt(1, kyThuId);
                                ps.setInt(2, hoKhauId);
                                ps.setInt(3, khoanThuId);
                                ps.setBigDecimal(4, donGia);
                                ps.setBigDecimal(5, dienTich);
                                ps.setBigDecimal(6, soTien);
                                ps.addBatch();
                                soPhieuThu++;
                            }
                        }
                        ps.executeBatch();
                    }
                }

                KyThu kyThu = new KyThu(kyThuId, thang, nam, hanNop, ngayLap, userId,
                        ghiChu != null && !ghiChu.trim().isEmpty() ? ghiChu.trim() : null);
                String json = String.format(Locale.ROOT,
                        "{\"id\":%d,\"thang\":%d,\"nam\":%d,\"han_nop\":\"%s\",\"ngay_lap\":\"%s\","
                                + "\"so_ho\":%d,\"so_khoan_thu\":%d,\"so_phieu_thu\":%d,\"ghi_chu\":%s}",
                        kyThuId, thang, nam, hanNop, ngayLap,
                        danhSachHo.size(), danhSachKhoanThu.size(), soPhieuThu,
                        ghiChu != null && !ghiChu.trim().isEmpty()
                                ? "\"" + escapeJson(ghiChu.trim()) + "\"" : "null");
                auditLogService.log(conn, userId, AuditLogService.ACTION_CREATE, "ky_thu", kyThuId, null, json, null);
                conn.commit();
                return kyThu;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(conn);
                if (e instanceof SQLIntegrityConstraintViolationException) {
                    throw new IllegalStateException("Kỳ thu tháng này đã tồn tại", e);
                }
                throw e;
            } finally {
                resetAutoCommit(conn);
            }
        }
    }

    public KyThu getKyThuByMonth(int thang, int nam) throws SQLException {
        String sql = "SELECT id, thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu "
                + "FROM ky_thu WHERE thang = ? AND nam = ?";
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, thang);
            ps.setInt(2, nam);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapKyThu(rs);
                }
            }
        }
        throw new NoSuchElementException("Không tìm thấy kỳ thu tháng " + thang + "/" + nam);
    }

    public BigDecimal tinhPhi(BigDecimal donGia, BigDecimal dienTich) {
        if (donGia == null || dienTich == null) {
            throw new IllegalArgumentException("Đơn giá và diện tích không được để trống.");
        }
        if (donGia.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Đơn giá không được âm.");
        }
        if (dienTich.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Diện tích phải lớn hơn 0.");
        }
        return donGia.multiply(dienTich).setScale(0, RoundingMode.HALF_UP);
    }

    public boolean xuatThongBaoThu(int kyThuId, File outputFile) throws SQLException {
        if (outputFile == null) {
            throw new IllegalArgumentException("Tệp xuất không được để trống.");
        }
        KyThu kyThu;
        LinkedHashMap<Integer, String> cotKhoanThu = new LinkedHashMap<>();
        LinkedHashMap<String, String> tenChuHoTheoMa = new LinkedHashMap<>();
        LinkedHashMap<String, Map<Integer, BigDecimal>> tienTheoMa = new LinkedHashMap<>();

        try (Connection conn = MysqlConnection.getConnection()) {
            String sqlKy = "SELECT id, thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu "
                    + "FROM ky_thu WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sqlKy)) {
                ps.setInt(1, kyThuId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new NoSuchElementException("Không tìm thấy kỳ thu có id = " + kyThuId);
                    }
                    kyThu = mapKyThu(rs);
                }
            }

            String sqlCot = "SELECT DISTINCT kt.id, kt.ten_khoan_thu FROM phieu_thu p "
                    + "JOIN khoan_thu kt ON kt.id = p.khoan_thu_id "
                    + "WHERE p.ky_thu_id = ? ORDER BY kt.id";
            try (PreparedStatement ps = conn.prepareStatement(sqlCot)) {
                ps.setInt(1, kyThuId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        cotKhoanThu.put(rs.getInt("id"), rs.getString("ten_khoan_thu"));
                    }
                }
            }

            String sqlPhieu = "SELECT h.ma_can_ho, h.ten_chu_ho, p.khoan_thu_id, p.so_tien_phai_nop "
                    + "FROM phieu_thu p JOIN ho_khau h ON h.id = p.ho_khau_id "
                    + "WHERE p.ky_thu_id = ? ORDER BY h.ma_can_ho, p.khoan_thu_id";
            try (PreparedStatement ps = conn.prepareStatement(sqlPhieu)) {
                ps.setInt(1, kyThuId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String maCanHo = rs.getString("ma_can_ho");
                        tenChuHoTheoMa.putIfAbsent(maCanHo, rs.getString("ten_chu_ho"));
                        BigDecimal soTien = rs.getBigDecimal("so_tien_phai_nop");
                        if (soTien == null) {
                            soTien = BigDecimal.ZERO;
                        }
                        tienTheoMa.computeIfAbsent(maCanHo, key -> new LinkedHashMap<>())
                                .put(rs.getInt("khoan_thu_id"), soTien);
                    }
                }
            }
        }

        List<String> headers = new ArrayList<>();
        headers.add("Mã căn hộ");
        headers.add("Chủ hộ");
        headers.addAll(cotKhoanThu.values());
        headers.add("Tổng tiền (VNĐ)");
        headers.add("Hạn nộp");

        String hanNop = kyThu.getHanNop() != null ? kyThu.getHanNop().format(DATE_FMT) : "";
        List<List<String>> rows = new ArrayList<>();
        for (Map.Entry<String, String> entry : tenChuHoTheoMa.entrySet()) {
            String maCanHo = entry.getKey();
            List<String> row = new ArrayList<>();
            row.add(maCanHo);
            row.add(entry.getValue() != null ? entry.getValue() : "");
            BigDecimal tong = BigDecimal.ZERO;
            Map<Integer, BigDecimal> tienTheoKhoan = tienTheoMa.get(maCanHo);
            for (Integer khoanThuId : cotKhoanThu.keySet()) {
                BigDecimal soTien = tienTheoKhoan != null ? tienTheoKhoan.get(khoanThuId) : null;
                if (soTien == null) {
                    row.add("0");
                } else {
                    row.add(formatTien(soTien));
                    tong = tong.add(soTien);
                }
            }
            row.add(formatTien(tong));
            row.add(hanNop);
            rows.add(row);
        }

        String title = "THÔNG BÁO THU PHÍ KỲ " + kyThu.getThang() + "/" + kyThu.getNam();
        boolean ok = ExcelExporter.exportTable(title, headers, rows, outputFile);
        if (ok) {
            int actorId = resolveActorUserId();
            auditLogService.log(actorId, AuditLogService.ACTION_EXPORT, "ky_thu", kyThuId, null, null, null);
        }
        return ok;
    }

    private KhoanThu timKhoanThuForUpdate(Connection conn, int id) throws SQLException {
        String sql = "SELECT id, ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, don_gia, "
                + "ngay_hieu_luc, ngay_ket_thuc, trang_thai, mo_ta, created_at "
                + "FROM khoan_thu WHERE id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapKhoanThu(rs);
                }
            }
        }
        return null;
    }

    private boolean tenDaTonTai(Connection conn, String ten, Integer boQuaId) throws SQLException {
        String sql = "SELECT id FROM khoan_thu WHERE ten_khoan_thu = ?"
                + (boQuaId != null ? " AND id <> ?" : "") + " LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ten);
            if (boQuaId != null) {
                ps.setInt(2, boQuaId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean maDaTonTai(Connection conn, String ma, Integer boQuaId) throws SQLException {
        String sql = "SELECT id FROM khoan_thu WHERE ma_khoan_thu = ?"
                + (boQuaId != null ? " AND id <> ?" : "") + " LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ma);
            if (boQuaId != null) {
                ps.setInt(2, boQuaId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private String sinhMaKhoanThu(Connection conn, String prefix) throws SQLException {
        String sql = "SELECT ma_khoan_thu FROM khoan_thu WHERE ma_khoan_thu LIKE ?";
        Set<String> daDung = new HashSet<>();
        int max = 0;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, prefix + "-%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String ma = rs.getString(1);
                    if (ma == null) {
                        continue;
                    }
                    daDung.add(ma.toUpperCase(Locale.ROOT));
                    String[] parts = ma.split("-");
                    if (parts.length >= 2) {
                        try {
                            max = Math.max(max, Integer.parseInt(parts[parts.length - 1]));
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }
        }
        int next = max + 1;
        String candidate;
        do {
            candidate = String.format("%s-%04d", prefix, next++);
        } while (daDung.contains(candidate.toUpperCase(Locale.ROOT)));
        return candidate;
    }

    private int layKhoaTuSinh(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (keys.next()) {
                return keys.getInt(1);
            }
        }
        throw new SQLException("Không lấy được khóa tự sinh.");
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

    private KyThu mapKyThu(ResultSet rs) throws SQLException {
        KyThu kyThu = new KyThu();
        kyThu.setId(rs.getInt("id"));
        kyThu.setThang(rs.getInt("thang"));
        kyThu.setNam(rs.getInt("nam"));
        java.sql.Date hanNop = rs.getDate("han_nop");
        if (hanNop != null) {
            kyThu.setHanNop(hanNop.toLocalDate());
        }
        java.sql.Date ngayLap = rs.getDate("ngay_lap");
        if (ngayLap != null) {
            kyThu.setNgayLap(ngayLap.toLocalDate());
        }
        kyThu.setNguoiLapId(rs.getInt("nguoi_lap_id"));
        kyThu.setGhiChu(rs.getString("ghi_chu"));
        return kyThu;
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

    private String toJson(KhoanThu kt) {
        return String.format(Locale.ROOT,
                "{\"id\":%d,\"ma_khoan_thu\":\"%s\",\"ten_khoan_thu\":\"%s\",\"loai_khoan_thu\":\"%s\","
                        + "\"don_gia\":%s,\"ngay_hieu_luc\":%s,\"ngay_ket_thuc\":%s,\"trang_thai\":\"%s\",\"mo_ta\":%s}",
                kt.getId(),
                escapeJson(kt.getMaKhoanThu()),
                escapeJson(kt.getTenKhoanThu()),
                escapeJson(kt.getLoaiKhoanThu()),
                kt.getDonGia() != null ? kt.getDonGia().toPlainString() : "0",
                kt.getNgayHieuLuc() != null ? "\"" + kt.getNgayHieuLuc() + "\"" : "null",
                kt.getNgayKetThuc() != null ? "\"" + kt.getNgayKetThuc() + "\"" : "null",
                escapeJson(kt.getTrangThai()),
                kt.getMoTa() != null ? "\"" + escapeJson(kt.getMoTa()) + "\"" : "null");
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
