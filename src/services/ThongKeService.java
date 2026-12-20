package services;

import models.KhoanThu;
import models.KyThu;
import models.ThongKeDong;
import utils.ExcelExporter;
import utils.MysqlConnection;
import utils.SessionManager;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ThongKeService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final AuditLogService auditLogService = new AuditLogService();

    // =========================================================================
    // DTO nội bộ cho Dashboard, UC13 (Tra cứu) & UC14 (Thống kê)
    // =========================================================================

    public static class HoKhauTraCuuRow {
        private final int id;
        private final String maCanHo;
        private final String tenChuHo;
        private final BigDecimal dienTich;
        private final String soDienThoai;
        private final int soNhanKhau;
        private final String tinhTrangPhiCode;
        private final String tinhTrangPhiLabel;
        private final String trangThaiHo;

        public HoKhauTraCuuRow(int id, String maCanHo, String tenChuHo, BigDecimal dienTich,
                               String soDienThoai, int soNhanKhau,
                               String tinhTrangPhiCode, String tinhTrangPhiLabel, String trangThaiHo) {
            this.id = id;
            this.maCanHo = maCanHo;
            this.tenChuHo = tenChuHo;
            this.dienTich = dienTich != null ? dienTich : BigDecimal.ZERO;
            this.soDienThoai = soDienThoai;
            this.soNhanKhau = soNhanKhau;
            this.tinhTrangPhiCode = tinhTrangPhiCode;
            this.tinhTrangPhiLabel = tinhTrangPhiLabel;
            this.trangThaiHo = trangThaiHo;
        }

        public int getId() { return id; }
        public String getMaCanHo() { return maCanHo; }
        public String getTenChuHo() { return tenChuHo; }
        public BigDecimal getDienTich() { return dienTich; }
        public String getSoDienThoai() { return soDienThoai; }
        public int getSoNhanKhau() { return soNhanKhau; }
        public String getTinhTrangPhiCode() { return tinhTrangPhiCode; }
        public String getTinhTrangPhiLabel() { return tinhTrangPhiLabel; }
        public String getTrangThaiHo() { return trangThaiHo; }
    }

    public static class NhanKhauTraCuuRow {
        private final int id;
        private final String maCanHo;
        private final String hoTen;
        private final LocalDate ngaySinh;
        private final String gioiTinh;
        private final String cccd;
        private final String quanHeChuHo;
        private final String ngheNghiep;
        private final String trangThai;

        public NhanKhauTraCuuRow(int id, String maCanHo, String hoTen, LocalDate ngaySinh,
                                 String gioiTinh, String cccd, String quanHeChuHo,
                                 String ngheNghiep, String trangThai) {
            this.id = id;
            this.maCanHo = maCanHo;
            this.hoTen = hoTen;
            this.ngaySinh = ngaySinh;
            this.gioiTinh = gioiTinh;
            this.cccd = cccd;
            this.quanHeChuHo = quanHeChuHo;
            this.ngheNghiep = ngheNghiep;
            this.trangThai = trangThai;
        }

        public int getId() { return id; }
        public String getMaCanHo() { return maCanHo; }
        public String getHoTen() { return hoTen; }
        public LocalDate getNgaySinh() { return ngaySinh; }
        public String getGioiTinh() { return gioiTinh; }
        public String getCccd() { return cccd; }
        public String getQuanHeChuHo() { return quanHeChuHo; }
        public String getNgheNghiep() { return ngheNghiep; }
        public String getTrangThai() { return trangThai; }
    }

    public static class BienLaiTraCuuRow {
        private final int id;
        private final String maBienLai;
        private final String maCanHo;
        private final String nguoiNop;
        private final String tenKhoanThu;
        private final String hinhThuc;
        private final LocalDate ngayNop;
        private final BigDecimal soTienNop;
        private final String trangThai;

        public BienLaiTraCuuRow(int id, String maBienLai, String maCanHo, String nguoiNop,
                                String tenKhoanThu, String hinhThuc, LocalDate ngayNop,
                                BigDecimal soTienNop, String trangThai) {
            this.id = id;
            this.maBienLai = maBienLai;
            this.maCanHo = maCanHo;
            this.nguoiNop = nguoiNop;
            this.tenKhoanThu = tenKhoanThu;
            this.hinhThuc = hinhThuc;
            this.ngayNop = ngayNop;
            this.soTienNop = soTienNop != null ? soTienNop : BigDecimal.ZERO;
            this.trangThai = trangThai;
        }

        public int getId() { return id; }
        public String getMaBienLai() { return maBienLai; }
        public String getMaCanHo() { return maCanHo; }
        public String getNguoiNop() { return nguoiNop; }
        public String getTenKhoanThu() { return tenKhoanThu; }
        public String getHinhThuc() { return hinhThuc; }
        public LocalDate getNgayNop() { return ngayNop; }
        public BigDecimal getSoTienNop() { return soTienNop; }
        public String getTrangThai() { return trangThai; }
    }

    public static class ThongKeTongHop {
        private final BigDecimal tongPhaiThuBatBuoc;
        private final BigDecimal tongDaThuBatBuoc;
        private final BigDecimal tongConThieuBatBuoc;
        private final BigDecimal tongDaThuTuNguyen;
        private final BigDecimal tongThucThuToanKy;
        private final double tyLeBatBuoc;
        private final int soHoChuaHoanThanh;
        private final int soHoThamGiaTuNguyen;
        private final List<ThongKeDong> danhSachDong;

        public ThongKeTongHop(BigDecimal tongPhaiThuBatBuoc, BigDecimal tongDaThuBatBuoc,
                              BigDecimal tongConThieuBatBuoc, BigDecimal tongDaThuTuNguyen,
                              BigDecimal tongThucThuToanKy, double tyLeBatBuoc,
                              int soHoChuaHoanThanh, int soHoThamGiaTuNguyen,
                              List<ThongKeDong> danhSachDong) {
            this.tongPhaiThuBatBuoc = tongPhaiThuBatBuoc;
            this.tongDaThuBatBuoc = tongDaThuBatBuoc;
            this.tongConThieuBatBuoc = tongConThieuBatBuoc;
            this.tongDaThuTuNguyen = tongDaThuTuNguyen;
            this.tongThucThuToanKy = tongThucThuToanKy;
            this.tyLeBatBuoc = tyLeBatBuoc;
            this.soHoChuaHoanThanh = soHoChuaHoanThanh;
            this.soHoThamGiaTuNguyen = soHoThamGiaTuNguyen;
            this.danhSachDong = danhSachDong;
        }

        public BigDecimal getTongPhaiThuBatBuoc() { return tongPhaiThuBatBuoc; }
        public BigDecimal getTongDaThuBatBuoc() { return tongDaThuBatBuoc; }
        public BigDecimal getTongConThieuBatBuoc() { return tongConThieuBatBuoc; }
        public BigDecimal getTongDaThuTuNguyen() { return tongDaThuTuNguyen; }
        public BigDecimal getTongThucThuToanKy() { return tongThucThuToanKy; }
        public double getTyLeBatBuoc() { return tyLeBatBuoc; }
        public int getSoHoChuaHoanThanh() { return soHoChuaHoanThanh; }
        public int getSoHoThamGiaTuNguyen() { return soHoThamGiaTuNguyen; }
        public List<ThongKeDong> getDanhSachDong() { return danhSachDong; }
    }

    public static class DashboardSummary {
        private final int soHoDangO;
        private final int soHoNgungSuDung;
        private final List<String> dsCanHoNgungSuDung;
        private final int tongNhanKhauCuTru;
        private final int soThuongTru;
        private final int soTamTru;
        private final int soTamVang;
        private final KyThu kyMoiNhat;
        private final ThongKeTongHop thongKeKyMoiNhat;
        private final List<String> dsCanHoChuaHoanThanh;
        private final List<String> dsTaiKhoanChoDuyet;
        private final List<BienLaiTraCuuRow> giaoDichGanDay;
        private final int tongSoBienLaiHopLeTrongKy;

        public DashboardSummary(int soHoDangO, int soHoNgungSuDung, List<String> dsCanHoNgungSuDung,
                                int tongNhanKhauCuTru, int soThuongTru, int soTamTru, int soTamVang,
                                KyThu kyMoiNhat, ThongKeTongHop thongKeKyMoiNhat,
                                List<String> dsCanHoChuaHoanThanh, List<String> dsTaiKhoanChoDuyet,
                                List<BienLaiTraCuuRow> giaoDichGanDay, int tongSoBienLaiHopLeTrongKy) {
            this.soHoDangO = soHoDangO;
            this.soHoNgungSuDung = soHoNgungSuDung;
            this.dsCanHoNgungSuDung = dsCanHoNgungSuDung;
            this.tongNhanKhauCuTru = tongNhanKhauCuTru;
            this.soThuongTru = soThuongTru;
            this.soTamTru = soTamTru;
            this.soTamVang = soTamVang;
            this.kyMoiNhat = kyMoiNhat;
            this.thongKeKyMoiNhat = thongKeKyMoiNhat;
            this.dsCanHoChuaHoanThanh = dsCanHoChuaHoanThanh;
            this.dsTaiKhoanChoDuyet = dsTaiKhoanChoDuyet;
            this.giaoDichGanDay = giaoDichGanDay;
            this.tongSoBienLaiHopLeTrongKy = tongSoBienLaiHopLeTrongKy;
        }

        public int getSoHoDangO() { return soHoDangO; }
        public int getSoHoNgungSuDung() { return soHoNgungSuDung; }
        public List<String> getDsCanHoNgungSuDung() { return dsCanHoNgungSuDung; }
        public int getTongNhanKhauCuTru() { return tongNhanKhauCuTru; }
        public int getSoThuongTru() { return soThuongTru; }
        public int getSoTamTru() { return soTamTru; }
        public int getSoTamVang() { return soTamVang; }
        public KyThu getKyMoiNhat() { return kyMoiNhat; }
        public ThongKeTongHop getThongKeKyMoiNhat() { return thongKeKyMoiNhat; }
        public List<String> getDsCanHoChuaHoanThanh() { return dsCanHoChuaHoanThanh; }
        public List<String> getDsTaiKhoanChoDuyet() { return dsTaiKhoanChoDuyet; }
        public List<BienLaiTraCuuRow> getGiaoDichGanDay() { return giaoDichGanDay; }
        public int getTongSoBienLaiHopLeTrongKy() { return tongSoBienLaiHopLeTrongKy; }
    }

    // =========================================================================
    // Kiểm tra phiên & phân quyền (NFR-006)
    // =========================================================================

    private int requireLoggedIn() {
        return SessionManager.getCurrentUserId();
    }

    private int requireCanViewNhanKhau() {
        int userId = requireLoggedIn();
        if (SessionManager.hasRole(AuthService.ROLE_THU_QUY)) {
            throw new SecurityException("Tài khoản Thủ quỹ không có quyền xem hoặc xuất danh sách nhân khẩu (NFR-006).");
        }
        return userId;
    }

    // =========================================================================
    // Danh mục bộ lọc (Kỳ thu, Khoản thu)
    // =========================================================================

    public List<KyThu> getAllKyThu() {
        requireLoggedIn();
        String sql = "SELECT id, thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu "
                   + "FROM ky_thu ORDER BY nam DESC, thang DESC";
        List<KyThu> list = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapKyThu(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi tải danh sách kỳ thu: " + e.getMessage(), e);
        }
        return list;
    }

    public List<KhoanThu> getAllKhoanThu() {
        requireLoggedIn();
        String sql = "SELECT id, ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, don_gia, "
                   + "ngay_hieu_luc, ngay_ket_thuc, trang_thai, mo_ta, created_at "
                   + "FROM khoan_thu ORDER BY loai_khoan_thu ASC, id ASC";
        List<KhoanThu> list = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapKhoanThu(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi tải danh mục khoản thu: " + e.getMessage(), e);
        }
        return list;
    }

    // =========================================================================
    // Dashboard dữ liệu thật
    // =========================================================================

    public DashboardSummary getDashboardSummary() {
        requireLoggedIn();
        int soHoDangO = 0;
        int soHoNgungSuDung = 0;
        List<String> dsCanHoNgung = new ArrayList<>();
        int soThuongTru = 0;
        int soTamTru = 0;
        int soTamVang = 0;
        KyThu kyMoiNhat = null;
        List<String> dsCanHoChuaHoanThanh = new ArrayList<>();
        List<String> dsChoDuyet = new ArrayList<>();
        List<BienLaiTraCuuRow> giaoDichGanDay = new ArrayList<>();
        int tongBienLaiHopLe = 0;

        try (Connection conn = MysqlConnection.getConnection()) {
            // 1. Hộ gia đình
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT ma_can_ho, trang_thai FROM ho_khau ORDER BY ma_can_ho ASC");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String st = rs.getString("trang_thai");
                    if ("DANG_O".equalsIgnoreCase(st)) {
                        soHoDangO++;
                    } else {
                        soHoNgungSuDung++;
                        dsCanHoNgung.add(rs.getString("ma_can_ho"));
                    }
                }
            }

            // 2. Nhân khẩu cư trú
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT trang_thai, COUNT(*) AS cnt FROM nhan_khau "
                  + "WHERE trang_thai <> 'KHONG_CON_CU_TRU' GROUP BY trang_thai");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String st = rs.getString("trang_thai");
                    int cnt = rs.getInt("cnt");
                    if ("THUONG_TRU".equals(st)) soThuongTru = cnt;
                    else if ("TAM_TRU".equals(st)) soTamTru = cnt;
                    else if ("TAM_VANG".equals(st)) soTamVang = cnt;
                }
            }

            // 3. Kỳ thu mới nhất
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT id, thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu "
                  + "FROM ky_thu ORDER BY nam DESC, thang DESC LIMIT 1");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    kyMoiNhat = mapKyThu(rs);
                }
            }

            // 4. Hộ chưa hoàn thành phí bắt buộc kỳ mới nhất
            if (kyMoiNhat != null) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT DISTINCT hk.ma_can_ho FROM phieu_thu pt "
                      + "JOIN ho_khau hk ON hk.id = pt.ho_khau_id "
                      + "WHERE pt.ky_thu_id = ? AND pt.trang_thai <> 'DA_NOP' "
                      + "ORDER BY hk.ma_can_ho ASC")) {
                    ps.setInt(1, kyMoiNhat.getId());
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            dsCanHoChuaHoanThanh.add(rs.getString("ma_can_ho"));
                        }
                    }
                }
            }

            // 5. Tài khoản chờ duyệt
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT ho_ten FROM users WHERE trang_thai = 'CHO_DUYET' ORDER BY id ASC");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    dsChoDuyet.add(rs.getString("ho_ten"));
                }
            }

            // 6. 5 giao dịch HOP_LE gần nhất & tổng số biên lai HOP_LE của kỳ mới nhất
            StringBuilder recentSql = new StringBuilder(
                    "SELECT nt.id, nt.ma_bien_lai, hk.ma_can_ho, nt.nguoi_nop, kt.ten_khoan_thu, "
                  + "nt.hinh_thuc, nt.ngay_nop, nt.so_tien_nop, nt.trang_thai "
                  + "FROM nop_tien nt "
                  + "JOIN ho_khau hk ON hk.id = nt.ho_khau_id "
                  + "JOIN khoan_thu kt ON kt.id = nt.khoan_thu_id "
                  + "LEFT JOIN phieu_thu pt ON pt.id = nt.phieu_thu_id "
                  + "WHERE nt.trang_thai = 'HOP_LE'");
            StringBuilder countSql = new StringBuilder(
                    "SELECT COUNT(*) FROM nop_tien nt "
                  + "LEFT JOIN phieu_thu pt ON pt.id = nt.phieu_thu_id "
                  + "WHERE nt.trang_thai = 'HOP_LE'");

            if (kyMoiNhat != null) {
                String kyCond = " AND (pt.ky_thu_id = ? OR (nt.phieu_thu_id IS NULL AND MONTH(nt.ngay_nop) = ? AND YEAR(nt.ngay_nop) = ?))";
                recentSql.append(kyCond);
                countSql.append(kyCond);
            }
            recentSql.append(" ORDER BY nt.ngay_nop DESC, nt.id DESC LIMIT 5");

            try (PreparedStatement ps = conn.prepareStatement(recentSql.toString())) {
                if (kyMoiNhat != null) {
                    ps.setInt(1, kyMoiNhat.getId());
                    ps.setInt(2, kyMoiNhat.getThang());
                    ps.setInt(3, kyMoiNhat.getNam());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        giaoDichGanDay.add(mapBienLaiRow(rs));
                    }
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(countSql.toString())) {
                if (kyMoiNhat != null) {
                    ps.setInt(1, kyMoiNhat.getId());
                    ps.setInt(2, kyMoiNhat.getThang());
                    ps.setInt(3, kyMoiNhat.getNam());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        tongBienLaiHopLe = rs.getInt(1);
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi tải dữ liệu Dashboard: " + e.getMessage(), e);
        }

        ThongKeTongHop thongKeKyMoiNhat = (kyMoiNhat != null)
                ? getThongKe(kyMoiNhat.getId(), "ALL", null, null, null)
                : new ThongKeTongHop(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, 0.0, 0, 0, new ArrayList<>());

        int tongNhanKhauCuTru = soThuongTru + soTamTru + soTamVang;
        return new DashboardSummary(
                soHoDangO, soHoNgungSuDung, dsCanHoNgung,
                tongNhanKhauCuTru, soThuongTru, soTamTru, soTamVang,
                kyMoiNhat, thongKeKyMoiNhat,
                dsCanHoChuaHoanThanh, dsChoDuyet,
                giaoDichGanDay, tongBienLaiHopLe
        );
    }

    // =========================================================================
    // UC13: Tra cứu đa tiêu chí (Hộ gia đình / Nhân khẩu / Biên lai)
    // =========================================================================

    public List<HoKhauTraCuuRow> searchHoKhau(String keyword, Integer kyThuId,
                                              Integer khoanThuId, String trangThaiNop) {
        requireLoggedIn();
        String kw = keyword != null ? keyword.trim() : "";
        String statusFilter = (trangThaiNop == null || trangThaiNop.isBlank())
                ? "ALL" : trangThaiNop.trim().toUpperCase();

        List<HoKhauTraCuuRow> result = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection()) {
            KhoanThu selectedKt = (khoanThuId != null) ? findKhoanThuById(conn, khoanThuId) : null;
            KyThu selectedKy = (kyThuId != null) ? findKyThuById(conn, kyThuId) : null;
            boolean isTuNguyenFilter = selectedKt != null && "TU_NGUYEN".equalsIgnoreCase(selectedKt.getLoaiKhoanThu());

            List<Object> params = new ArrayList<>();
            StringBuilder sql = new StringBuilder();

            if (isTuNguyenFilter) {
                sql.append("SELECT hk.id, hk.ma_can_ho, hk.ten_chu_ho, hk.dien_tich, hk.so_dien_thoai, hk.trang_thai, ")
                   .append("(SELECT COUNT(*) FROM nhan_khau nk WHERE nk.ho_khau_id = hk.id AND nk.trang_thai <> 'KHONG_CON_CU_TRU') AS so_nhan_khau, ")
                   .append("COALESCE(nt_agg.so_gd, 0) AS so_phieu, ")
                   .append("0 AS tong_phai_nop, ")
                   .append("COALESCE(nt_agg.tong_da_nop, 0) AS tong_da_nop ")
                   .append("FROM ho_khau hk ")
                   .append("LEFT JOIN (")
                   .append("  SELECT ho_khau_id, COUNT(*) AS so_gd, SUM(so_tien_nop) AS tong_da_nop ")
                   .append("  FROM nop_tien WHERE trang_thai = 'HOP_LE' AND khoan_thu_id = ? ");
                params.add(khoanThuId);
                if (selectedKy != null) {
                    sql.append("  AND MONTH(ngay_nop) = ? AND YEAR(ngay_nop) = ? ");
                    params.add(selectedKy.getThang());
                    params.add(selectedKy.getNam());
                }
                sql.append("  GROUP BY ho_khau_id")
                   .append(") nt_agg ON nt_agg.ho_khau_id = hk.id WHERE 1=1");
            } else {
                sql.append("SELECT hk.id, hk.ma_can_ho, hk.ten_chu_ho, hk.dien_tich, hk.so_dien_thoai, hk.trang_thai, ")
                   .append("(SELECT COUNT(*) FROM nhan_khau nk WHERE nk.ho_khau_id = hk.id AND nk.trang_thai <> 'KHONG_CON_CU_TRU') AS so_nhan_khau, ")
                   .append("COALESCE(pt_agg.so_phieu, 0) AS so_phieu, ")
                   .append("COALESCE(pt_agg.tong_phai_nop, 0) AS tong_phai_nop, ")
                   .append("COALESCE(pt_agg.tong_da_nop, 0) AS tong_da_nop ")
                   .append("FROM ho_khau hk ")
                   .append("LEFT JOIN (")
                   .append("  SELECT ho_khau_id, COUNT(*) AS so_phieu, ")
                   .append("         SUM(so_tien_phai_nop) AS tong_phai_nop, ")
                   .append("         SUM(so_tien_da_nop) AS tong_da_nop ")
                   .append("  FROM phieu_thu WHERE 1=1");
                if (kyThuId != null) {
                    sql.append(" AND ky_thu_id = ?");
                    params.add(kyThuId);
                }
                if (khoanThuId != null) {
                    sql.append(" AND khoan_thu_id = ?");
                    params.add(khoanThuId);
                }
                sql.append("  GROUP BY ho_khau_id")
                   .append(") pt_agg ON pt_agg.ho_khau_id = hk.id WHERE 1=1");
            }

            if (!kw.isEmpty()) {
                sql.append(" AND (hk.ma_can_ho LIKE ? OR hk.ten_chu_ho LIKE ? OR hk.so_dien_thoai LIKE ?)");
                String like = "%" + kw + "%";
                params.add(like);
                params.add(like);
                params.add(like);
            }
            sql.append(" ORDER BY hk.trang_thai ASC, hk.ma_can_ho ASC");

            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int soPhieu = rs.getInt("so_phieu");
                        BigDecimal phaiNop = nonNull(rs.getBigDecimal("tong_phai_nop"));
                        BigDecimal daNop = nonNull(rs.getBigDecimal("tong_da_nop"));

                        String phiCode;
                        String phiLabel;
                        if (isTuNguyenFilter) {
                            if (daNop.compareTo(BigDecimal.ZERO) > 0) {
                                phiCode = "DA_NOP";
                                phiLabel = "Đã đóng góp " + formatMoney(daNop) + " VNĐ";
                            } else {
                                phiCode = "CHUA_NOP";
                                phiLabel = "Chưa đóng góp";
                            }
                        } else if (soPhieu == 0) {
                            phiCode = "CHUA_LAP";
                            phiLabel = "Chưa lập phiếu";
                        } else if (daNop.compareTo(phaiNop) >= 0) {
                            phiCode = "DA_NOP";
                            phiLabel = "Đã nộp đủ (" + formatMoney(daNop) + " VNĐ)";
                        } else if (daNop.compareTo(BigDecimal.ZERO) > 0) {
                            BigDecimal thieu = phaiNop.subtract(daNop);
                            phiCode = "NOP_MOT_PHAN";
                            phiLabel = "Nộp một phần (thiếu " + formatMoney(thieu) + " VNĐ)";
                        } else {
                            phiCode = "CHUA_NOP";
                            phiLabel = "Chưa nộp (thiếu " + formatMoney(phaiNop) + " VNĐ)";
                        }

                        if (!"ALL".equals(statusFilter) && !statusFilter.equals(phiCode)) {
                            continue;
                        }

                        result.add(new HoKhauTraCuuRow(
                                rs.getInt("id"),
                                rs.getString("ma_can_ho"),
                                rs.getString("ten_chu_ho"),
                                rs.getBigDecimal("dien_tich"),
                                rs.getString("so_dien_thoai"),
                                rs.getInt("so_nhan_khau"),
                                phiCode,
                                phiLabel,
                                rs.getString("trang_thai")
                        ));
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi tra cứu hộ gia đình: " + e.getMessage(), e);
        }
        return result;
    }

    public List<NhanKhauTraCuuRow> searchNhanKhau(String keyword, String trangThai, String gioiTinh) {
        requireCanViewNhanKhau();
        String kw = keyword != null ? keyword.trim() : "";

        StringBuilder sql = new StringBuilder(
                "SELECT nk.id, hk.ma_can_ho, nk.ho_ten, nk.ngay_sinh, nk.gioi_tinh, "
              + "nk.cccd, nk.quan_he_chu_ho, nk.nghe_nghiep, nk.trang_thai "
              + "FROM nhan_khau nk "
              + "JOIN ho_khau hk ON hk.id = nk.ho_khau_id "
              + "WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (!kw.isEmpty()) {
            sql.append(" AND (nk.ho_ten LIKE ? OR nk.cccd LIKE ? OR hk.ma_can_ho LIKE ?)");
            String like = "%" + kw + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai.trim())) {
            sql.append(" AND nk.trang_thai = ?");
            params.add(trangThai.trim().toUpperCase());
        }
        if (gioiTinh != null && !gioiTinh.isBlank() && !"ALL".equalsIgnoreCase(gioiTinh.trim())) {
            sql.append(" AND nk.gioi_tinh = ?");
            params.add(gioiTinh.trim().toUpperCase());
        }
        sql.append(" ORDER BY hk.ma_can_ho ASC, CASE WHEN nk.quan_he_chu_ho = 'Chủ hộ' THEN 0 ELSE 1 END, nk.ho_ten ASC");

        List<NhanKhauTraCuuRow> list = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date ns = rs.getDate("ngay_sinh");
                    list.add(new NhanKhauTraCuuRow(
                            rs.getInt("id"),
                            rs.getString("ma_can_ho"),
                            rs.getString("ho_ten"),
                            ns != null ? ns.toLocalDate() : null,
                            rs.getString("gioi_tinh"),
                            rs.getString("cccd"),
                            rs.getString("quan_he_chu_ho"),
                            rs.getString("nghe_nghiep"),
                            rs.getString("trang_thai")
                    ));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi tra cứu nhân khẩu: " + e.getMessage(), e);
        }
        return list;
    }

    public List<BienLaiTraCuuRow> searchBienLai(String keyword, Integer kyThuId,
                                                Integer khoanThuId, String trangThai) {
        requireLoggedIn();
        String kw = keyword != null ? keyword.trim() : "";

        List<BienLaiTraCuuRow> list = new ArrayList<>();
        try (Connection conn = MysqlConnection.getConnection()) {
            KyThu selectedKy = null;
            if (kyThuId != null) {
                selectedKy = findKyThuById(conn, kyThuId);
                if (selectedKy == null) {
                    return list;
                }
            }

            StringBuilder sql = new StringBuilder(
                    "SELECT nt.id, nt.ma_bien_lai, hk.ma_can_ho, nt.nguoi_nop, kt.ten_khoan_thu, "
                  + "nt.hinh_thuc, nt.ngay_nop, nt.so_tien_nop, nt.trang_thai "
                  + "FROM nop_tien nt "
                  + "JOIN ho_khau hk ON hk.id = nt.ho_khau_id "
                  + "JOIN khoan_thu kt ON kt.id = nt.khoan_thu_id "
                  + "LEFT JOIN phieu_thu pt ON pt.id = nt.phieu_thu_id "
                  + "WHERE 1=1");
            List<Object> params = new ArrayList<>();

            if (!kw.isEmpty()) {
                sql.append(" AND (nt.ma_bien_lai LIKE ? OR hk.ma_can_ho LIKE ? OR nt.nguoi_nop LIKE ?)");
                String like = "%" + kw + "%";
                params.add(like);
                params.add(like);
                params.add(like);
            }
            if (selectedKy != null) {
                sql.append(" AND (pt.ky_thu_id = ? OR (nt.phieu_thu_id IS NULL AND MONTH(nt.ngay_nop) = ? AND YEAR(nt.ngay_nop) = ?))");
                params.add(selectedKy.getId());
                params.add(selectedKy.getThang());
                params.add(selectedKy.getNam());
            }
            if (khoanThuId != null) {
                sql.append(" AND nt.khoan_thu_id = ?");
                params.add(khoanThuId);
            }
            if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai.trim())) {
                sql.append(" AND nt.trang_thai = ?");
                params.add(trangThai.trim().toUpperCase());
            }
            sql.append(" ORDER BY nt.ngay_nop DESC, nt.id DESC");

            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapBienLaiRow(rs));
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi tra cứu biên lai thu phí: " + e.getMessage(), e);
        }
        return list;
    }

    // =========================================================================
    // UC14: Thống kê tình hình thu phí (chỉ tính nop_tien.trang_thai = 'HOP_LE')
    // =========================================================================

    public ThongKeTongHop getThongKe(Integer kyThuId, String loaiKhoanThu, Integer khoanThuId,
                                     LocalDate tuNgay, LocalDate denNgay) {
        requireLoggedIn();
        if (tuNgay != null && denNgay != null && denNgay.isBefore(tuNgay)) {
            throw new IllegalArgumentException("Khoảng ngày không hợp lệ (Đến ngày phải lớn hơn hoặc bằng Từ ngày).");
        }

        String loaiFilter = (loaiKhoanThu == null || loaiKhoanThu.isBlank())
                ? "ALL" : loaiKhoanThu.trim().toUpperCase();
        boolean hasDateRange = (tuNgay != null || denNgay != null);

        List<ThongKeDong> rows = new ArrayList<>();
        BigDecimal tongPhaiThuBB = BigDecimal.ZERO;
        BigDecimal tongDaThuBB = BigDecimal.ZERO;
        BigDecimal tongConThieuBB = BigDecimal.ZERO;
        BigDecimal tongDaThuTN = BigDecimal.ZERO;
        int soHoChuaHoanThanh = 0;
        int soHoThamGiaTN = 0;

        try (Connection conn = MysqlConnection.getConnection()) {
            KyThu selectedKy = null;
            if (kyThuId != null) {
                selectedKy = findKyThuById(conn, kyThuId);
                if (selectedKy == null) {
                    return new ThongKeTongHop(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                            BigDecimal.ZERO, BigDecimal.ZERO, 0.0, 0, 0, rows);
                }
            }

            // 1. Lấy danh sách khoản thu phù hợp bộ lọc
            StringBuilder ktSql = new StringBuilder(
                    "SELECT id, ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, don_gia, "
                  + "ngay_hieu_luc, ngay_ket_thuc, trang_thai, mo_ta, created_at "
                  + "FROM khoan_thu WHERE 1=1");
            List<Object> ktParams = new ArrayList<>();
            if (!"ALL".equals(loaiFilter)) {
                ktSql.append(" AND loai_khoan_thu = ?");
                ktParams.add(loaiFilter);
            }
            if (khoanThuId != null) {
                ktSql.append(" AND id = ?");
                ktParams.add(khoanThuId);
            }
            ktSql.append(" ORDER BY loai_khoan_thu ASC, id ASC");

            List<KhoanThu> danhMuc = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(ktSql.toString())) {
                for (int i = 0; i < ktParams.size(); i++) {
                    ps.setObject(i + 1, ktParams.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        danhMuc.add(mapKhoanThu(rs));
                    }
                }
            }

            // 2. Tổng hợp định mức phải thu từ phieu_thu (chỉ khoản bắt buộc)
            Map<Integer, BigDecimal> phaiThuMap = new HashMap<>();
            Map<Integer, Integer> tongSoHoMap = new HashMap<>();
            Map<Integer, Integer> soHoDaNopDuMap = new HashMap<>();

            StringBuilder ptSql = new StringBuilder(
                    "SELECT pt.khoan_thu_id, "
                  + "COUNT(DISTINCT pt.ho_khau_id) AS tong_so_ho, "
                  + "COALESCE(SUM(pt.so_tien_phai_nop), 0) AS tong_phai_thu, "
                  + "COUNT(DISTINCT CASE WHEN pt.trang_thai = 'DA_NOP' THEN pt.ho_khau_id END) AS so_ho_da_nop_du "
                  + "FROM phieu_thu pt WHERE 1=1");
            List<Object> ptParams = new ArrayList<>();
            if (selectedKy != null) {
                ptSql.append(" AND pt.ky_thu_id = ?");
                ptParams.add(selectedKy.getId());
            }
            if (khoanThuId != null) {
                ptSql.append(" AND pt.khoan_thu_id = ?");
                ptParams.add(khoanThuId);
            }
            ptSql.append(" GROUP BY pt.khoan_thu_id");

            try (PreparedStatement ps = conn.prepareStatement(ptSql.toString())) {
                for (int i = 0; i < ptParams.size(); i++) {
                    ps.setObject(i + 1, ptParams.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int ktId = rs.getInt("khoan_thu_id");
                        tongSoHoMap.put(ktId, rs.getInt("tong_so_ho"));
                        phaiThuMap.put(ktId, nonNull(rs.getBigDecimal("tong_phai_thu")));
                        soHoDaNopDuMap.put(ktId, rs.getInt("so_ho_da_nop_du"));
                    }
                }
            }

            // 3. Tổng hợp thực thu hợp lệ từ nop_tien (loại trừ tuyệt đối DA_HUY)
            Map<Integer, BigDecimal> daThuMap = new HashMap<>();
            Map<Integer, Integer> soHoCoNopMap = new HashMap<>();

            StringBuilder ntSql = new StringBuilder(
                    "SELECT nt.khoan_thu_id, "
                  + "COALESCE(SUM(nt.so_tien_nop), 0) AS tong_da_thu, "
                  + "COUNT(DISTINCT nt.ho_khau_id) AS so_ho_co_nop "
                  + "FROM nop_tien nt "
                  + "LEFT JOIN phieu_thu pt ON pt.id = nt.phieu_thu_id "
                  + "WHERE nt.trang_thai = 'HOP_LE'");
            List<Object> ntParams = new ArrayList<>();
            if (selectedKy != null) {
                ntSql.append(" AND (pt.ky_thu_id = ? OR (nt.phieu_thu_id IS NULL AND MONTH(nt.ngay_nop) = ? AND YEAR(nt.ngay_nop) = ?))");
                ntParams.add(selectedKy.getId());
                ntParams.add(selectedKy.getThang());
                ntParams.add(selectedKy.getNam());
            }
            if (khoanThuId != null) {
                ntSql.append(" AND nt.khoan_thu_id = ?");
                ntParams.add(khoanThuId);
            }
            if (tuNgay != null) {
                ntSql.append(" AND nt.ngay_nop >= ?");
                ntParams.add(Date.valueOf(tuNgay));
            }
            if (denNgay != null) {
                ntSql.append(" AND nt.ngay_nop <= ?");
                ntParams.add(Date.valueOf(denNgay));
            }
            ntSql.append(" GROUP BY nt.khoan_thu_id");

            try (PreparedStatement ps = conn.prepareStatement(ntSql.toString())) {
                for (int i = 0; i < ntParams.size(); i++) {
                    ps.setObject(i + 1, ntParams.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int ktId = rs.getInt("khoan_thu_id");
                        daThuMap.put(ktId, nonNull(rs.getBigDecimal("tong_da_thu")));
                        soHoCoNopMap.put(ktId, rs.getInt("so_ho_co_nop"));
                    }
                }
            }

            // 4. Đếm hộ chưa hoàn thành bắt buộc
            if (!"TU_NGUYEN".equals(loaiFilter)) {
                StringBuilder chuaHtSql = new StringBuilder(
                        "SELECT COUNT(DISTINCT pt.ho_khau_id) FROM phieu_thu pt WHERE pt.trang_thai <> 'DA_NOP'");
                List<Object> chuaHtParams = new ArrayList<>();
                if (selectedKy != null) {
                    chuaHtSql.append(" AND pt.ky_thu_id = ?");
                    chuaHtParams.add(selectedKy.getId());
                }
                if (khoanThuId != null) {
                    chuaHtSql.append(" AND pt.khoan_thu_id = ?");
                    chuaHtParams.add(khoanThuId);
                }
                try (PreparedStatement ps = conn.prepareStatement(chuaHtSql.toString())) {
                    for (int i = 0; i < chuaHtParams.size(); i++) {
                        ps.setObject(i + 1, chuaHtParams.get(i));
                    }
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            soHoChuaHoanThanh = rs.getInt(1);
                        }
                    }
                }
            }

            // 5. Đếm số hộ tham gia đóng góp tự nguyện (HOP_LE)
            if (!"BAT_BUOC".equals(loaiFilter)) {
                StringBuilder tnHoSql = new StringBuilder(
                        "SELECT COUNT(DISTINCT nt.ho_khau_id) FROM nop_tien nt "
                      + "JOIN khoan_thu kt ON kt.id = nt.khoan_thu_id "
                      + "WHERE nt.trang_thai = 'HOP_LE' AND kt.loai_khoan_thu = 'TU_NGUYEN'");
                List<Object> tnHoParams = new ArrayList<>();
                if (selectedKy != null) {
                    tnHoSql.append(" AND MONTH(nt.ngay_nop) = ? AND YEAR(nt.ngay_nop) = ?");
                    tnHoParams.add(selectedKy.getThang());
                    tnHoParams.add(selectedKy.getNam());
                }
                if (khoanThuId != null) {
                    tnHoSql.append(" AND nt.khoan_thu_id = ?");
                    tnHoParams.add(khoanThuId);
                }
                if (tuNgay != null) {
                    tnHoSql.append(" AND nt.ngay_nop >= ?");
                    tnHoParams.add(Date.valueOf(tuNgay));
                }
                if (denNgay != null) {
                    tnHoSql.append(" AND nt.ngay_nop <= ?");
                    tnHoParams.add(Date.valueOf(denNgay));
                }
                try (PreparedStatement ps = conn.prepareStatement(tnHoSql.toString())) {
                    for (int i = 0; i < tnHoParams.size(); i++) {
                        ps.setObject(i + 1, tnHoParams.get(i));
                    }
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            soHoThamGiaTN = rs.getInt(1);
                        }
                    }
                }
            }

            // 6. Ghép từng dòng ThongKeDong
            for (KhoanThu kt : danhMuc) {
                boolean isTuNguyen = "TU_NGUYEN".equalsIgnoreCase(kt.getLoaiKhoanThu());
                BigDecimal daThu = daThuMap.getOrDefault(kt.getId(), BigDecimal.ZERO);

                if (isTuNguyen) {
                    int soHoNop = soHoCoNopMap.getOrDefault(kt.getId(), 0);
                    rows.add(new ThongKeDong(
                            kt.getId(), kt.getTenKhoanThu(), kt.getLoaiKhoanThu(),
                            soHoNop, 0, BigDecimal.ZERO, daThu, BigDecimal.ZERO, 0.0
                    ));
                    tongDaThuTN = tongDaThuTN.add(daThu);
                } else {
                    int tongSoHo = tongSoHoMap.getOrDefault(kt.getId(), 0);
                    int soHoNop = hasDateRange
                            ? soHoCoNopMap.getOrDefault(kt.getId(), 0)
                            : soHoDaNopDuMap.getOrDefault(kt.getId(), 0);
                    BigDecimal phaiThu = phaiThuMap.getOrDefault(kt.getId(), BigDecimal.ZERO);
                    BigDecimal conThieu = phaiThu.subtract(daThu).max(BigDecimal.ZERO);
                    double tyLe = calcPercent(daThu, phaiThu);

                    rows.add(new ThongKeDong(
                            kt.getId(), kt.getTenKhoanThu(), kt.getLoaiKhoanThu(),
                            soHoNop, tongSoHo, phaiThu, daThu, conThieu, tyLe
                    ));
                    tongPhaiThuBB = tongPhaiThuBB.add(phaiThu);
                    tongDaThuBB = tongDaThuBB.add(daThu);
                    tongConThieuBB = tongConThieuBB.add(conThieu);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi tổng hợp thống kê thu phí: " + e.getMessage(), e);
        }

        BigDecimal tongThucThuToanKy = tongDaThuBB.add(tongDaThuTN);
        double tyLeBatBuoc = calcPercent(tongDaThuBB, tongPhaiThuBB);

        return new ThongKeTongHop(
                tongPhaiThuBB, tongDaThuBB, tongConThieuBB,
                tongDaThuTN, tongThucThuToanKy, tyLeBatBuoc,
                soHoChuaHoanThanh, soHoThamGiaTN, rows
        );
    }

    // =========================================================================
    // Xuất Excel (.xlsx UTF-8) qua ExcelExporter.exportTable(...) + Audit Log
    // =========================================================================

    public boolean exportTraCuuHoKhau(List<HoKhauTraCuuRow> rows, File outputFile) {
        int userId = requireLoggedIn();
        if (outputFile == null) return false;
        if (rows == null || rows.isEmpty()) {
            throw new IllegalStateException("Không có dữ liệu hộ gia đình để xuất Excel.");
        }

        String title = "KẾT QUẢ TRA CỨU HỘ GIA ĐÌNH — BLUEMOON (Ngày xuất: " + LocalDate.now().format(DATE_FMT) + ")";
        List<String> headers = Arrays.asList(
                "STT", "Mã căn hộ", "Chủ hộ", "Diện tích (m²)", "SĐT",
                "Số nhân khẩu", "Tình trạng phí", "Trạng thái hộ"
        );
        List<List<String>> data = new ArrayList<>();
        int stt = 1;
        for (HoKhauTraCuuRow r : rows) {
            data.add(Arrays.asList(
                    String.valueOf(stt++),
                    nullToEmpty(r.getMaCanHo()),
                    nullToEmpty(r.getTenChuHo()),
                    r.getDienTich().stripTrailingZeros().toPlainString(),
                    nullToEmpty(r.getSoDienThoai()),
                    String.valueOf(r.getSoNhanKhau()),
                    nullToEmpty(r.getTinhTrangPhiLabel()),
                    formatTrangThaiHo(r.getTrangThaiHo())
            ));
        }

        boolean ok = ExcelExporter.exportTable(title, headers, data, outputFile);
        if (ok) {
            auditLogService.log(
                    userId, AuditLogService.ACTION_EXPORT, "tra_cuu_ho_khau", null, null,
                    "{\"file\":\"" + escapeJson(outputFile.getName()) + "\",\"rows\":" + rows.size() + "}",
                    "Xuất kết quả tra cứu hộ gia đình ra Excel (UC13)"
            );
        }
        return ok;
    }

    public boolean exportTraCuuNhanKhau(List<NhanKhauTraCuuRow> rows, File outputFile) {
        int userId = requireCanViewNhanKhau();
        if (outputFile == null) return false;
        if (rows == null || rows.isEmpty()) {
            throw new IllegalStateException("Không có dữ liệu nhân khẩu để xuất Excel.");
        }

        String title = "KẾT QUẢ TRA CỨU NHÂN KHẨU — BLUEMOON (Ngày xuất: " + LocalDate.now().format(DATE_FMT) + ")";
        List<String> headers = Arrays.asList(
                "STT", "Căn hộ", "Họ và tên", "Ngày sinh", "Giới tính",
                "Số CCCD", "Quan hệ chủ hộ", "Trạng thái cư trú"
        );
        List<List<String>> data = new ArrayList<>();
        int stt = 1;
        for (NhanKhauTraCuuRow r : rows) {
            data.add(Arrays.asList(
                    String.valueOf(stt++),
                    nullToEmpty(r.getMaCanHo()),
                    nullToEmpty(r.getHoTen()),
                    r.getNgaySinh() != null ? r.getNgaySinh().format(DATE_FMT) : "",
                    formatGioiTinh(r.getGioiTinh()),
                    nullToEmpty(r.getCccd()),
                    nullToEmpty(r.getQuanHeChuHo()),
                    formatTrangThaiNhanKhau(r.getTrangThai())
            ));
        }

        boolean ok = ExcelExporter.exportTable(title, headers, data, outputFile);
        if (ok) {
            auditLogService.log(
                    userId, AuditLogService.ACTION_EXPORT, "tra_cuu_nhan_khau", null, null,
                    "{\"file\":\"" + escapeJson(outputFile.getName()) + "\",\"rows\":" + rows.size() + "}",
                    "Xuất kết quả tra cứu nhân khẩu ra Excel (UC13)"
            );
        }
        return ok;
    }

    public boolean exportTraCuuBienLai(List<BienLaiTraCuuRow> rows, File outputFile) {
        int userId = requireLoggedIn();
        if (outputFile == null) return false;
        if (rows == null || rows.isEmpty()) {
            throw new IllegalStateException("Không có dữ liệu biên lai để xuất Excel.");
        }

        String title = "KẾT QUẢ TRA CỨU PHIẾU THU / BIÊN LAI — BLUEMOON (Ngày xuất: " + LocalDate.now().format(DATE_FMT) + ")";
        List<String> headers = Arrays.asList(
                "STT", "Mã biên lai", "Căn hộ", "Người nộp", "Khoản thu",
                "Hình thức", "Ngày nộp", "Số tiền (VNĐ)", "Trạng thái"
        );
        List<List<String>> data = new ArrayList<>();
        int stt = 1;
        for (BienLaiTraCuuRow r : rows) {
            data.add(Arrays.asList(
                    String.valueOf(stt++),
                    nullToEmpty(r.getMaBienLai()),
                    nullToEmpty(r.getMaCanHo()),
                    nullToEmpty(r.getNguoiNop()),
                    nullToEmpty(r.getTenKhoanThu()),
                    formatHinhThuc(r.getHinhThuc()),
                    r.getNgayNop() != null ? r.getNgayNop().format(DATE_FMT) : "",
                    formatMoney(r.getSoTienNop()),
                    formatTrangThaiBienLai(r.getTrangThai())
            ));
        }

        boolean ok = ExcelExporter.exportTable(title, headers, data, outputFile);
        if (ok) {
            auditLogService.log(
                    userId, AuditLogService.ACTION_EXPORT, "tra_cuu_bien_lai", null, null,
                    "{\"file\":\"" + escapeJson(outputFile.getName()) + "\",\"rows\":" + rows.size() + "}",
                    "Xuất kết quả tra cứu biên lai ra Excel (UC13)"
            );
        }
        return ok;
    }

    public boolean exportThongKe(ThongKeTongHop tongHop, String kyLabel,
                                 LocalDate tuNgay, LocalDate denNgay, File outputFile) {
        int userId = requireLoggedIn();
        if (outputFile == null) return false;
        if (tongHop == null || tongHop.getDanhSachDong().isEmpty()) {
            throw new IllegalStateException("Không có dữ liệu thống kê để xuất báo cáo Excel.");
        }

        String rangeSuffix = "";
        if (tuNgay != null || denNgay != null) {
            rangeSuffix = " | Từ " + (tuNgay != null ? tuNgay.format(DATE_FMT) : "...")
                        + " đến " + (denNgay != null ? denNgay.format(DATE_FMT) : "...");
        }
        String title = "BÁO CÁO THỐNG KÊ THU PHÍ CHUNG CƯ BLUEMOON — "
                     + (kyLabel != null && !kyLabel.isBlank() ? kyLabel.toUpperCase() : "TẤT CẢ KỲ")
                     + rangeSuffix
                     + " (Ngày xuất: " + LocalDate.now().format(DATE_FMT) + ")";

        List<String> headers = Arrays.asList(
                "STT", "Khoản thu", "Loại", "Số hộ nộp / Tổng",
                "Phải thu (VNĐ)", "Đã thu hợp lệ (VNĐ)", "Còn thiếu (VNĐ)", "Tỷ lệ (%)"
        );

        List<List<String>> data = new ArrayList<>();
        int stt = 1;
        for (ThongKeDong d : tongHop.getDanhSachDong()) {
            data.add(Arrays.asList(
                    String.valueOf(stt++),
                    nullToEmpty(d.getTenKhoanThu()),
                    d.isTuNguyen() ? "Tự nguyện" : "Bắt buộc",
                    d.isTuNguyen() ? (d.getSoHoDaNop() + " hộ") : (d.getSoHoDaNop() + " / " + d.getTongSoHo()),
                    d.isTuNguyen() ? "—" : formatMoney(d.getTongPhaiThu()),
                    formatMoney(d.getTongDaThu()),
                    d.isTuNguyen() ? "—" : formatMoney(d.getTongConThieu()),
                    d.isTuNguyen() ? "—" : formatPercent(d.getTyLeHoanThanh())
            ));
        }

        data.add(Arrays.asList(
                "", "TỔNG BẮT BUỘC", "Bắt buộc",
                "Còn " + tongHop.getSoHoChuaHoanThanh() + " hộ thiếu",
                formatMoney(tongHop.getTongPhaiThuBatBuoc()),
                formatMoney(tongHop.getTongDaThuBatBuoc()),
                formatMoney(tongHop.getTongConThieuBatBuoc()),
                formatPercent(tongHop.getTyLeBatBuoc())
        ));
        data.add(Arrays.asList(
                "", "TỔNG THỰC THU TOÀN KỲ (HỢP LỆ)", "Bắt buộc + Tự nguyện",
                "Tự nguyện: " + tongHop.getSoHoThamGiaTuNguyen() + " hộ",
                "—",
                formatMoney(tongHop.getTongThucThuToanKy()),
                "—",
                "—"
        ));

        boolean ok = ExcelExporter.exportTable(title, headers, data, outputFile);
        if (ok) {
            auditLogService.log(
                    userId, AuditLogService.ACTION_EXPORT, "thong_ke_thu_phi", null, null,
                    "{\"file\":\"" + escapeJson(outputFile.getName())
                            + "\",\"rows\":" + tongHop.getDanhSachDong().size()
                            + ",\"tong_thuc_thu\":" + tongHop.getTongThucThuToanKy().toPlainString() + "}",
                    "Xuất báo cáo thống kê thu phí ra Excel (UC14)"
            );
        }
        return ok;
    }

    // =========================================================================
    // Helper định dạng & ánh xạ JDBC
    // =========================================================================

    public static String formatMoney(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        DecimalFormat df = new DecimalFormat("#,##0", symbols);
        return df.format(amount != null ? amount.setScale(0, RoundingMode.HALF_UP) : BigDecimal.ZERO);
    }

    public static String formatPercent(double value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setDecimalSeparator(',');
        DecimalFormat df = new DecimalFormat("0.0", symbols);
        return df.format(value) + "%";
    }

    public static String formatTrangThaiHo(String code) {
        if ("DANG_O".equalsIgnoreCase(code)) return "Đang ở";
        if ("NGUNG_SU_DUNG".equalsIgnoreCase(code)) return "Ngừng sử dụng";
        return code != null ? code : "";
    }

    public static String formatGioiTinh(String code) {
        if ("NAM".equalsIgnoreCase(code)) return "Nam";
        if ("NU".equalsIgnoreCase(code)) return "Nữ";
        return code != null ? code : "";
    }

    public static String formatTrangThaiNhanKhau(String code) {
        if (code == null) return "";
        switch (code.toUpperCase()) {
            case "THUONG_TRU": return "Thường trú";
            case "TAM_TRU": return "Tạm trú";
            case "TAM_VANG": return "Tạm vắng";
            case "KHONG_CON_CU_TRU": return "Không còn cư trú";
            default: return code;
        }
    }

    public static String formatHinhThuc(String code) {
        if ("CHUYEN_KHOAN".equalsIgnoreCase(code)) return "Chuyển khoản";
        if ("TIEN_MAT".equalsIgnoreCase(code)) return "Tiền mặt";
        return code != null ? code : "";
    }

    public static String formatTrangThaiBienLai(String code) {
        if ("HOP_LE".equalsIgnoreCase(code)) return "Hợp lệ";
        if ("DA_HUY".equalsIgnoreCase(code)) return "Đã hủy";
        return code != null ? code : "";
    }

    private double calcPercent(BigDecimal part, BigDecimal total) {
        if (total == null || total.compareTo(BigDecimal.ZERO) <= 0 || part == null) {
            return 0.0;
        }
        return part.multiply(BigDecimal.valueOf(100))
                   .divide(total, 2, RoundingMode.HALF_UP)
                   .doubleValue();
    }

    private KyThu findKyThuById(Connection conn, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu FROM ky_thu WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapKyThu(rs) : null;
            }
        }
    }

    private KhoanThu findKhoanThuById(Connection conn, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, ma_khoan_thu, ten_khoan_thu, loai_khoan_thu, don_gia, "
              + "ngay_hieu_luc, ngay_ket_thuc, trang_thai, mo_ta, created_at FROM khoan_thu WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapKhoanThu(rs) : null;
            }
        }
    }

    private KyThu mapKyThu(ResultSet rs) throws SQLException {
        Date han = rs.getDate("han_nop");
        Date lap = rs.getDate("ngay_lap");
        return new KyThu(
                rs.getInt("id"),
                rs.getInt("thang"),
                rs.getInt("nam"),
                han != null ? han.toLocalDate() : null,
                lap != null ? lap.toLocalDate() : null,
                rs.getInt("nguoi_lap_id"),
                rs.getString("ghi_chu")
        );
    }

    private KhoanThu mapKhoanThu(ResultSet rs) throws SQLException {
        Date hl = rs.getDate("ngay_hieu_luc");
        Date kt = rs.getDate("ngay_ket_thuc");
        Timestamp ts = rs.getTimestamp("created_at");
        return new KhoanThu(
                rs.getInt("id"),
                rs.getString("ma_khoan_thu"),
                rs.getString("ten_khoan_thu"),
                rs.getString("loai_khoan_thu"),
                rs.getBigDecimal("don_gia"),
                hl != null ? hl.toLocalDate() : null,
                kt != null ? kt.toLocalDate() : null,
                rs.getString("trang_thai"),
                rs.getString("mo_ta"),
                ts != null ? ts.toLocalDateTime() : null
        );
    }

    private BienLaiTraCuuRow mapBienLaiRow(ResultSet rs) throws SQLException {
        Date ngay = rs.getDate("ngay_nop");
        return new BienLaiTraCuuRow(
                rs.getInt("id"),
                rs.getString("ma_bien_lai"),
                rs.getString("ma_can_ho"),
                rs.getString("nguoi_nop"),
                rs.getString("ten_khoan_thu"),
                rs.getString("hinh_thuc"),
                ngay != null ? ngay.toLocalDate() : null,
                rs.getBigDecimal("so_tien_nop"),
                rs.getString("trang_thai")
        );
    }

    private BigDecimal nonNull(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private String nullToEmpty(String s) {
        return s != null ? s : "";
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}