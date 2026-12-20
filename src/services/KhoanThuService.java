package services;

import models.HoKhau;
import models.KhoanThu;
import models.KyThu;
import models.PhieuThu;
import models.User;
import utils.ExcelExporter;
import utils.MysqlConnection;
import utils.SessionManager;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Statement;
import java.sql.Types;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class KhoanThuService {
    private static final DateTimeFormatter DINH_DANG_NGAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AuditLogService auditLogService =
            new AuditLogService();

    private int requireBqtUser(String permissionError) {
        User user = SessionManager.getCurrentUser();
        if (user == null) {
            throw new IllegalStateException("Chưa có người dùng đăng nhập trong phiên hiện tại.");
        }
        String role = user.getRole();
        if (user.getId() <= 0 || !"HOAT_DONG".equals(user.getTrangThai())
                || !(AuthService.ROLE_TRUONG_BQT.equalsIgnoreCase(role)
                || AuthService.ROLE_THANH_VIEN_BQT.equalsIgnoreCase(role))) {
            throw new SecurityException(permissionError);
        }
        return user.getId();
    }

    private void requireBqtUser(int userId, String permissionError) {
        if (SessionManager.getCurrentUserId() != userId) {
            throw new SecurityException("Thông tin người thực hiện không hợp lệ");
        }
        requireBqtUser(permissionError);
    }

    // 1. Chuyển một dòng dữ liệu MySQL thành đối tượng KhoanThu
    private KhoanThu mapKhoanThu(ResultSet rs) throws SQLException {

        KhoanThu kt = new KhoanThu();

        kt.setId(rs.getInt("id"));
        kt.setMaKhoanThu(rs.getString("ma_khoan_thu"));
        kt.setTenKhoanThu(rs.getString("ten_khoan_thu"));
        kt.setLoaiKhoanThu(rs.getString("loai_khoan_thu"));
        kt.setDonGia(rs.getBigDecimal("don_gia"));

        kt.setNgayHieuLuc(
                rs.getObject("ngay_hieu_luc", LocalDate.class)
        );

        kt.setNgayKetThuc(
                rs.getObject("ngay_ket_thuc", LocalDate.class)
        );

        kt.setTrangThai(rs.getString("trang_thai"));
        kt.setMoTa(rs.getString("mo_ta"));

        kt.setCreatedAt(
                rs.getObject("created_at", LocalDateTime.class)
        );

        return kt;
    }

    // 2. Lấy danh sách tất cả khoản thu
    public List<KhoanThu> getAllKhoanThu() throws SQLException {
        SessionManager.getCurrentUserId();

        List<KhoanThu> danhSach = new ArrayList<>();

        String sql = "SELECT * FROM khoan_thu ORDER BY id ASC";

        try (
                Connection conn = MysqlConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()
        ) {

            while (rs.next()) {

                KhoanThu kt = mapKhoanThu(rs);

                danhSach.add(kt);
            }
        }

        return danhSach;
    }

    // 3. Tìm khoản thu theo ID
    public KhoanThu getKhoanThuById(int id) throws SQLException {
        SessionManager.getCurrentUserId();

        String sql = "SELECT * FROM khoan_thu WHERE id = ?";

        try (
                Connection conn = MysqlConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)
        ) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapKhoanThu(rs);
                }
            }
        }

        return null;
    }

    // 4. Kiểm tra trùng mã khoản thu
    public boolean isMaKhoanThuExists(String maKhoanThu)
            throws SQLException {
        SessionManager.getCurrentUserId();

        String sql = "SELECT 1 FROM khoan_thu "
                + "WHERE ma_khoan_thu = ? LIMIT 1";

        try (
                Connection conn = MysqlConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)
        ) {

            ps.setString(1, maKhoanThu);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next();
            }
        }
    }

    // 5. Kiểm tra trùng tên khoản thu
    public boolean isTenKhoanThuExists(String tenKhoanThu)
            throws SQLException {
        SessionManager.getCurrentUserId();

        String sql = "SELECT 1 FROM khoan_thu "
                + "WHERE ten_khoan_thu = ? LIMIT 1";

        try (
                Connection conn = MysqlConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)
        ) {

            ps.setString(1, tenKhoanThu);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next();
            }
        }
    }

    // 6. Kiểm tra dữ liệu của hai loại khoản thu
    public void validateKhoanThuTuNguyen(KhoanThu kt) {
        validateThongTinChung(kt);
        // Không áp giá theo m². Nếu bỏ trống, khi ghi sẽ lưu 0.
        if (kt.getDonGia() != null && kt.getDonGia().signum() != 0) {
            throw new IllegalArgumentException("Đợt tự nguyện không áp dụng đơn giá");
        }
    }

    public void validateKhoanThuBatBuoc(KhoanThu kt) {
        validateThongTinChung(kt);
        // Kiểm tra đơn giá
        if (kt.getDonGia() == null
                || kt.getDonGia().compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException(
                    "Đơn giá khoản thu bắt buộc phải lớn hơn 0"
            );
        }

        // Kiểm tra đơn giá phù hợp DECIMAL(15,2)
        try {
            BigDecimal gia = kt.getDonGia()
                    .setScale(2, RoundingMode.UNNECESSARY);

            if (gia.precision() > 15) {
                throw new IllegalArgumentException(
                        "Đơn giá vượt quá giới hạn cho phép"
                );
            }

        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "Đơn giá chỉ được có tối đa 2 chữ số thập phân"
            );
        }

    }

    private void validateThongTinChung(KhoanThu kt) {
        // Kiểm tra đối tượng
        if (kt == null) {
            throw new IllegalArgumentException(
                    "Thông tin khoản thu không được để trống"
            );
        }

        // Mã nhập sẵn phải đáp ứng giới hạn của cột trong MySQL.
        String maKhoanThu = kt.getMaKhoanThu();
        if (maKhoanThu != null && !maKhoanThu.isBlank() && maKhoanThu.length() > 20) {
            throw new IllegalArgumentException(
                    "Mã khoản thu không được vượt quá 20 ký tự"
            );
        }

        // Kiểm tra tên khoản thu
        if (kt.getTenKhoanThu() == null
                || kt.getTenKhoanThu().isBlank()) {

            throw new IllegalArgumentException(
                    "Tên khoản thu không được để trống"
            );
        }

        if (kt.getTenKhoanThu().length() > 100) {
            throw new IllegalArgumentException(
                    "Tên khoản thu không được vượt quá 100 ký tự"
            );
        }

        // Kiểm tra ngày hiệu lực
        if (kt.getNgayHieuLuc() == null) {
            throw new IllegalArgumentException(
                    "Ngày hiệu lực không được để trống"
            );
        }

        // Kiểm tra ngày kết thúc
        if (kt.getNgayKetThuc() != null
                && kt.getNgayKetThuc().isBefore(kt.getNgayHieuLuc())) {

            throw new IllegalArgumentException(
                    "Ngày kết thúc không được trước ngày hiệu lực"
            );
        }
    }

    // Kiểm tra trùng mã trong cùng Transaction
    private boolean isMaKhoanThuExists(
            Connection conn,
            String maKhoanThu
    ) throws SQLException {

        String sql = """
                SELECT 1
                FROM khoan_thu
                WHERE ma_khoan_thu = ?
                LIMIT 1
                """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, maKhoanThu);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // Kiểm tra trùng tên trong cùng Transaction
    private boolean isTenKhoanThuExists(
            Connection conn,
            String tenKhoanThu
    ) throws SQLException {

        String sql = """
                SELECT 1
                FROM khoan_thu
                WHERE ten_khoan_thu = ?
                LIMIT 1
                """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, tenKhoanThu);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // 7. Tạo khoản thu bắt buộc
    public int createKhoanThuBatBuoc(
            KhoanThu kt,
            int userId
    ) throws SQLException {

        try (Connection conn = MysqlConnection.getConnection()) {

            return createKhoanThuBatBuoc(kt, userId, conn);
        }
    }


    int createKhoanThuBatBuoc(
            KhoanThu kt,
            int userId,
            Connection conn
    ) throws SQLException {

        return taoKhoanThu(kt, userId, conn, false);
    }

    public int createKhoanThuTuNguyen(KhoanThu kt, int userId) throws SQLException {
        try (Connection conn = MysqlConnection.getConnection()) {
            return createKhoanThuTuNguyen(kt, userId, conn);
        }
    }

    int createKhoanThuTuNguyen(KhoanThu kt, int userId, Connection conn) throws SQLException {
        return taoKhoanThu(kt, userId, conn, true);
    }

    // Bên gọi cung cấp một kết nối riêng và đóng sau khi sử dụng.
    private int taoKhoanThu(KhoanThu kt, int userId, Connection conn, boolean tuNguyen)
            throws SQLException {
        requireBqtUser(userId, "Bạn không có quyền tạo khoản thu");

        // Bước 2: Kiểm tra dữ liệu đầu vào
        if (tuNguyen) validateKhoanThuTuNguyen(kt);
        else validateKhoanThuBatBuoc(kt);
        String loai = tuNguyen ? "TU_NGUYEN" : "BAT_BUOC";
        BigDecimal gia = tuNguyen ? BigDecimal.ZERO : kt.getDonGia();
        // Khi form không nhập mã, hệ thống tự sinh. Vẫn hỗ trợ mã truyền sẵn.
        String maKhoanThu = kt.getMaKhoanThu();
        if (maKhoanThu == null || maKhoanThu.isBlank()) {
            maKhoanThu = (tuNguyen ? "TN-" : "KT-")
                    + UUID.randomUUID().toString().replace("-", "").substring(0, 17);
        }
        if (!conn.getAutoCommit()) {
            throw new IllegalStateException("Cần kết nối riêng chưa mở giao dịch");
        }

        // Bước 3: Chuẩn bị câu lệnh SQL
        String sql = """
                INSERT INTO khoan_thu (
                    ma_khoan_thu,
                    ten_khoan_thu,
                    loai_khoan_thu,
                    don_gia,
                    ngay_hieu_luc,
                    ngay_ket_thuc,
                    trang_thai,
                    mo_ta
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;

        // Bước 4: Bắt đầu Transaction
        conn.setAutoCommit(false);

        try {

            // Bước 5: Kiểm tra trùng mã
            if (isMaKhoanThuExists(conn, maKhoanThu)) {

                throw new IllegalArgumentException(
                        "Mã khoản thu đã tồn tại"
                );
            }

            // Bước 6: Kiểm tra trùng tên
            if (isTenKhoanThuExists(conn, kt.getTenKhoanThu())) {

                throw new IllegalArgumentException(
                        "Tên khoản thu đã tồn tại"
                );
            }

            int idMoi;

            // Bước 7: Thêm khoản thu
            try (PreparedStatement ps = conn.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setString(1, maKhoanThu);
                ps.setString(2, kt.getTenKhoanThu());
                ps.setString(3, loai);
                ps.setBigDecimal(4, gia);
                ps.setObject(5, kt.getNgayHieuLuc());

                if (kt.getNgayKetThuc() == null) {

                    ps.setNull(6, Types.DATE);

                } else {

                    ps.setObject(6, kt.getNgayKetThuc());
                }

                ps.setString(7, "DANG_AP_DUNG");
                ps.setString(8, kt.getMoTa());

                int soDong;

                try {
                    soDong = ps.executeUpdate();

                } catch (SQLException e) {

                    if (e.getErrorCode() == 1062) {
                        throw new IllegalArgumentException(
                                "Mã hoặc tên khoản thu đã tồn tại", e
                        );
                    }

                    throw e;
                }

                if (soDong != 1) {
                    throw new SQLException(
                            "Không thể thêm khoản thu"
                    );
                }

                // Bước 8: Lấy ID vừa tạo
                try (ResultSet keys = ps.getGeneratedKeys()) {

                    if (!keys.next()) {
                        throw new SQLException(
                                "Không lấy được ID khoản thu"
                        );
                    }

                    idMoi = keys.getInt(1);
                }
            }

            // Bước 9: Chuẩn bị nội dung Audit Log
            // MySQL tự escape tên có dấu nháy và ký tự đặc biệt trong JSON.
            String giaTriSau;
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT JSON_OBJECT('ma_khoan_thu', ma_khoan_thu,
                        'ten_khoan_thu', ten_khoan_thu, 'loai_khoan_thu', loai_khoan_thu,
                        'don_gia', don_gia, 'ngay_hieu_luc', ngay_hieu_luc,
                        'ngay_ket_thuc', ngay_ket_thuc, 'trang_thai', trang_thai)
                    FROM khoan_thu WHERE id=?
                    """)) {
                ps.setInt(1, idMoi);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new SQLException("Không đọc được khoản thu vừa tạo");
                    giaTriSau = rs.getString(1);
                }
            }

            // Bước 10: Ghi Audit Log
            auditLogService.log(
                    conn,
                    userId,
                    AuditLogService.ACTION_CREATE,
                    "khoan_thu",
                    idMoi,
                    null,
                    giaTriSau,
                    tuNguyen ? "Tạo đợt đóng góp tự nguyện" : "Tạo khoản thu bắt buộc"
            );

            // Bước 11: Xác nhận giao dịch
            conn.commit();

            return idMoi;

        } catch (SQLException | RuntimeException e) {

            try {
                conn.rollback();

            } catch (SQLException rollbackError) {
                e.addSuppressed(rollbackError);
            }

            throw e;
        }
    }

    public void updateDonGia(int id, BigDecimal donGiaMoi, LocalDate ngayHieuLuc,
                             int userId) throws SQLException {
        try (Connection conn = MysqlConnection.getConnection()) {
            updateDonGia(id, donGiaMoi, ngayHieuLuc, userId, conn);
        }
    }

    // Truyền kết nối riêng cho một giao dịch. Bên gọi chịu trách nhiệm đóng kết nối.
    void updateDonGia(int id, BigDecimal donGiaMoi, LocalDate ngayHieuLuc,
                      int userId, Connection conn) throws SQLException {
        requireBqtUser(userId, "Bạn không có quyền cập nhật đơn giá");
        if (id <= 0 || donGiaMoi == null || donGiaMoi.signum() <= 0) {
            throw new IllegalArgumentException("ID và đơn giá phải lớn hơn 0");
        }
        BigDecimal gia;
        try {
            gia = donGiaMoi.setScale(2, java.math.RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Đơn giá chỉ được có tối đa 2 chữ số thập phân", e);
        }
        if (gia.precision() > 15) {
            throw new IllegalArgumentException("Đơn giá vượt giới hạn DECIMAL(15,2)");
        }
        LocalDate homNay = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        if (!homNay.equals(ngayHieuLuc)) {
            throw new IllegalArgumentException("Bản này chỉ hỗ trợ thay đổi có hiệu lực hôm nay");
        }
        if (!conn.getAutoCommit()) {
            throw new IllegalStateException("Cần kết nối riêng chưa mở giao dịch");
        }

        conn.setAutoCommit(false);
        try {
            String sql = """
            SELECT don_gia, loai_khoan_thu, trang_thai, ngay_hieu_luc, ngay_ket_thuc
            FROM khoan_thu WHERE id = ? FOR UPDATE
            """;
            BigDecimal giaCu;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new IllegalArgumentException("Không tìm thấy khoản thu");
                    if (!"BAT_BUOC".equals(rs.getString("loai_khoan_thu"))) {
                        throw new IllegalArgumentException("Chỉ đổi đơn giá khoản thu bắt buộc");
                    }
                    LocalDate batDau = rs.getObject("ngay_hieu_luc", LocalDate.class);
                    LocalDate ketThuc = rs.getObject("ngay_ket_thuc", LocalDate.class);
                    if (!"DANG_AP_DUNG".equals(rs.getString("trang_thai"))
                            || homNay.isBefore(batDau)
                            || (ketThuc != null && homNay.isAfter(ketThuc))) {
                        throw new IllegalArgumentException("Khoản thu không còn hoặc chưa có hiệu lực");
                    }
                    giaCu = rs.getBigDecimal("don_gia");
                }
            }
            if (giaCu.compareTo(gia) == 0) {
                throw new IllegalArgumentException("Đơn giá mới trùng đơn giá hiện tại");
            }

            // Giữ ngày bắt đầu của khoản thu. Ngày đổi giá được ghi trong nhật ký.
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE khoan_thu SET don_gia = ? WHERE id = ?")) {
                ps.setBigDecimal(1, gia);
                ps.setInt(2, id);
                if (ps.executeUpdate() != 1) throw new SQLException("Không cập nhật được đơn giá");
            }

            String truoc = "{\"don_gia\":" + giaCu.toPlainString() + "}";
            String sau = "{\"don_gia\":" + gia.toPlainString()
                    + ",\"ngay_doi_gia\":\"" + homNay + "\"}";
            auditLogService.log(conn, userId, AuditLogService.ACTION_UPDATE,
                    "khoan_thu", id, truoc, sau, "Cập nhật đơn giá khoản thu bắt buộc");
            conn.commit();
        } catch (SQLException | RuntimeException e) {
            try {
                conn.rollback();
            } catch (SQLException rollbackError) {
                e.addSuppressed(rollbackError);
            }
            throw e;
        }
    }
    public void ngungApDung(int id, int userId) throws SQLException {
        try (Connection conn = MysqlConnection.getConnection()) {
            ngungApDung(id, userId, conn);
        }
    }

    // Dùng kết nối riêng cho một giao dịch, đóng sau khi gọi.
    void ngungApDung(int id, int userId, Connection conn) throws SQLException {
        requireBqtUser(userId, "Bạn không có quyền ngừng khoản thu");
        if (id <= 0) throw new IllegalArgumentException("ID không hợp lệ");
        if (!conn.getAutoCommit()) throw new IllegalStateException("Cần kết nối riêng");
        conn.setAutoCommit(false);
        try {
            String sql = """
            SELECT loai_khoan_thu, trang_thai FROM khoan_thu WHERE id=? FOR UPDATE
            """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new IllegalArgumentException("Không tìm thấy khoản thu");
                    if (!"BAT_BUOC".equals(rs.getString("loai_khoan_thu")))
                        throw new IllegalArgumentException("Chỉ hỗ trợ khoản thu bắt buộc");
                    if (!"DANG_AP_DUNG".equals(rs.getString("trang_thai")))
                        throw new IllegalArgumentException("Khoản thu đã ngừng áp dụng");
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE khoan_thu SET trang_thai='NGUNG_AP_DUNG' WHERE id=?")) {
                ps.setInt(1, id);
                if (ps.executeUpdate() != 1) throw new SQLException("Không ngừng được khoản thu");
            }
            auditLogService.log(conn, userId, AuditLogService.ACTION_UPDATE, "khoan_thu", id,
                    "{\"trang_thai\":\"DANG_AP_DUNG\"}", "{\"trang_thai\":\"NGUNG_AP_DUNG\"}",
                    "Ngừng áp dụng khoản thu bắt buộc");
            conn.commit();
        } catch (SQLException | RuntimeException e) {
            try {
                conn.rollback();
            } catch (SQLException rollbackError) {
                e.addSuppressed(rollbackError);
            }
            throw e;
        }
    }
    public int lapKyThu(int thang, int nam, LocalDate hanNop, String ghiChu) throws SQLException {
        try (Connection conn = MysqlConnection.getConnection()) {
            return lapKyThu(thang, nam, hanNop, ghiChu, conn);
        }
    }

    // Dùng một kết nối riêng cho mỗi lần gọi. Bên gọi đóng sau khi dùng.
    int lapKyThu(int thang, int nam, LocalDate hanNop, String ghiChu, Connection conn)
            throws SQLException {
        int userId = requireBqtUser("Bạn không có quyền lập kỳ thu");
        LocalDate ngayLap = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        LocalDate moc = kiemTraKyThu(thang, nam, hanNop, ngayLap);
        if (!conn.getAutoCommit()) throw new IllegalStateException("Cần kết nối riêng");
        conn.setAutoCommit(false);
        try {
            int id = themKyThu(conn, thang, nam, hanNop, ngayLap, userId, ghiChu);
            List<String> thieuDienTich = getCanHoThieuDienTich(conn);
            int soPhieu = sinhPhieuThu(conn, id, moc);
            if (soPhieu == 0) {
                String thongBao = "Không có phiếu đủ điều kiện";
                if (!thieuDienTich.isEmpty()) {
                    thongBao += ". Căn hộ thiếu diện tích: " + String.join(", ", thieuDienTich);
                }
                throw new IllegalStateException(thongBao);
            }
            String sau = "{\"thang\":" + thang + ",\"nam\":" + nam
                    + ",\"han_nop\":\"" + hanNop + "\",\"so_phieu\":" + soPhieu
                    + ",\"so_can_ho_thieu_dien_tich\":" + thieuDienTich.size() + "}";
            auditLogService.log(conn, userId, AuditLogService.ACTION_CREATE,
                    "ky_thu", id, null, sau, "Lập kỳ thu và sinh phiếu");
            conn.commit();
            return id;
        } catch (SQLException | RuntimeException e) {
            try {
                conn.rollback();
            } catch (SQLException rollbackError) {
                e.addSuppressed(rollbackError);
            }
            throw e;
        }
    }

    static LocalDate kiemTraKyThu(int thang, int nam, LocalDate hanNop, LocalDate ngayLap) {
        if (thang < 1 || thang > 12) throw new IllegalArgumentException("Tháng phải từ 1 đến 12");
        if (nam < 2000 || nam > 9999) throw new IllegalArgumentException("Năm không hợp lệ");
        if (hanNop == null || hanNop.isBefore(ngayLap) || hanNop.getYear() > 9999)
            throw new IllegalArgumentException("Hạn nộp không hợp lệ");
        // Quy ước thử: xét hiệu lực khoản thu vào ngày đầu tháng của kỳ.
        return LocalDate.of(nam, thang, 1);
    }

    private int themKyThu(Connection c, int thang, int nam, LocalDate hanNop,
                          LocalDate ngayLap, int userId, String ghiChu) throws SQLException {
        String sql = """
            INSERT INTO ky_thu(thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu)
            VALUES (?, ?, ?, ?, ?, ?)
            """;
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, thang);
            ps.setInt(2, nam);
            ps.setObject(3, hanNop);
            ps.setObject(4, ngayLap);
            ps.setInt(5, userId);
            ps.setString(6, ghiChu);
            // UNIQUE(thang, nam) bảo vệ cả khi hai người lập cùng lúc.
            try {
                if (ps.executeUpdate() != 1) throw new SQLException("Không thêm được kỳ thu");
            } catch (SQLException e) {
                if (e.getErrorCode() == 1062)
                    throw new IllegalArgumentException("Kỳ thu đã tồn tại", e);
                throw e;
            }
            if (ps.getWarnings() != null) throw ps.getWarnings();
            try (ResultSet ids = ps.getGeneratedKeys()) {
                if (!ids.next()) throw new SQLException("Không lấy được ID kỳ thu");
                return ids.getInt(1);
            }
        }
    }

    private int sinhPhieuThu(Connection c, int kyId, LocalDate moc) throws SQLException {
        // Mỗi cặp hộ và khoản bắt buộc sinh một phiếu. Dùng DECIMAL của MySQL.
        String sql = """
            INSERT INTO phieu_thu(ky_thu_id, ho_khau_id, khoan_thu_id,
                don_gia_ap_dung, dien_tich_ap_dung, so_tien_phai_nop, so_tien_da_nop, trang_thai)
            SELECT ?, h.id, k.id, k.don_gia, h.dien_tich,
                   ROUND(k.don_gia * h.dien_tich, 0), 0, 'CHUA_NOP'
            FROM ho_khau h CROSS JOIN khoan_thu k
            WHERE h.trang_thai='DANG_O' AND h.dien_tich > 0 AND k.loai_khoan_thu='BAT_BUOC'
              AND k.trang_thai='DANG_AP_DUNG' AND k.ngay_hieu_luc <= ?
              AND (k.ngay_ket_thuc IS NULL OR k.ngay_ket_thuc >= ?)
            """;
        int n;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, kyId);
            ps.setObject(2, moc);
            ps.setObject(3, moc);
            n = ps.executeUpdate();
            if (ps.getWarnings() != null) throw ps.getWarnings();
        }
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT 1 FROM phieu_thu WHERE ky_thu_id=?
                  AND (don_gia_ap_dung <= 0 OR so_tien_phai_nop <>
                       ROUND(don_gia_ap_dung * dien_tich_ap_dung, 0)) LIMIT 1
                """)) {
            ps.setInt(1, kyId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) throw new IllegalStateException("Đơn giá hoặc số tiền không hợp lệ");
            }
        }
        return n;
    }

    public List<String> getCanHoThieuDienTich() throws SQLException {
        requireBqtUser("Bạn không có quyền xem căn hộ thiếu diện tích");
        try (Connection conn = MysqlConnection.getConnection()) {
            return getCanHoThieuDienTich(conn);
        }
    }

    List<String> getCanHoThieuDienTich(Connection conn) throws SQLException {
        String sql = """
                SELECT ma_can_ho FROM ho_khau
                WHERE trang_thai = 'DANG_O' AND (dien_tich IS NULL OR dien_tich <= 0)
                ORDER BY ma_can_ho, id
                """;
        List<String> canHo = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                canHo.add(rs.getString("ma_can_ho"));
            }
        }
        return canHo;
    }

    public List<KyThu> getAllKyThu() throws SQLException {
        requireBqtUser("Bạn không có quyền xem kỳ thu");
        try (Connection conn = MysqlConnection.getConnection()) {
            return getAllKyThu(conn);
        }
    }

    List<KyThu> getAllKyThu(Connection conn) throws SQLException {
        List<KyThu> kyThu = new ArrayList<>();
        String sql = """
                SELECT id, thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu
                FROM ky_thu ORDER BY nam DESC, thang DESC
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                kyThu.add(mapKyThu(rs));
            }
        }
        return kyThu;
    }

    public KyThu getKyThuByMonth(int thang, int nam) throws SQLException {
        requireBqtUser("Bạn không có quyền xem kỳ thu");
        try (Connection conn = MysqlConnection.getConnection()) {
            return getKyThuByMonth(thang, nam, conn);
        }
    }

    KyThu getKyThuByMonth(int thang, int nam, Connection conn) throws SQLException {
        if (thang < 1 || thang > 12 || nam < 2000 || nam > 9999) {
            throw new IllegalArgumentException("Tháng hoặc năm không hợp lệ");
        }
        String sql = """
                SELECT id, thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu
                FROM ky_thu WHERE thang = ? AND nam = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, thang);
            ps.setInt(2, nam);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapKyThu(rs) : null;
            }
        }
    }

    private KyThu mapKyThu(ResultSet rs) throws SQLException {
        return new KyThu(rs.getInt("id"), rs.getInt("thang"), rs.getInt("nam"),
                rs.getObject("han_nop", LocalDate.class), rs.getObject("ngay_lap", LocalDate.class),
                rs.getInt("nguoi_lap_id"), rs.getString("ghi_chu"));
    }

    public List<PhieuThu> getChiTietPhieuThu(int kyThuId) throws SQLException {
        requireBqtUser("Bạn không có quyền xem chi tiết kỳ thu");
        try (Connection conn = MysqlConnection.getConnection()) {
            return getChiTietPhieuThu(kyThuId, conn);
        }
    }

    List<PhieuThu> getChiTietPhieuThu(int kyThuId, Connection conn) throws SQLException {
        if (kyThuId <= 0) throw new IllegalArgumentException("ID kỳ thu không hợp lệ");
        String sql = """
                SELECT p.id, p.ky_thu_id, p.ho_khau_id, p.khoan_thu_id, p.don_gia_ap_dung,
                       p.dien_tich_ap_dung, p.so_tien_phai_nop, p.so_tien_da_nop, p.trang_thai
                FROM phieu_thu p
                JOIN ho_khau h ON h.id = p.ho_khau_id
                WHERE p.ky_thu_id = ?
                ORDER BY h.ma_can_ho, h.id, p.khoan_thu_id
                """;
        List<PhieuThu> danhSach = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, kyThuId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    danhSach.add(new PhieuThu(rs.getInt("id"), rs.getInt("ky_thu_id"),
                            rs.getInt("ho_khau_id"), rs.getInt("khoan_thu_id"),
                            rs.getBigDecimal("don_gia_ap_dung"), rs.getBigDecimal("dien_tich_ap_dung"),
                            rs.getBigDecimal("so_tien_phai_nop"), rs.getBigDecimal("so_tien_da_nop"),
                            rs.getString("trang_thai")));
                }
            }
        }
        return danhSach;
    }

    public Map<Integer, HoKhau> getThongTinHoCuaKyThu(int kyThuId) throws SQLException {
        requireBqtUser("Bạn không có quyền xem chi tiết kỳ thu");
        if (kyThuId <= 0) throw new IllegalArgumentException("ID kỳ thu không hợp lệ");
        String sql = """
                SELECT h.id, h.ma_can_ho, h.ten_chu_ho FROM ho_khau h
                WHERE EXISTS (SELECT 1 FROM phieu_thu p WHERE p.ky_thu_id = ? AND p.ho_khau_id = h.id)
                """;
        Map<Integer, HoKhau> danhSach = new LinkedHashMap<>();
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, kyThuId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    HoKhau ho = new HoKhau();
                    ho.setId(rs.getInt("id"));
                    ho.setMaCanHo(rs.getString("ma_can_ho"));
                    ho.setTenChuHo(rs.getString("ten_chu_ho"));
                    danhSach.put(ho.getId(), ho);
                }
            }
        }
        return danhSach;
    }

    public boolean xuatThongBaoThu(int kyThuId, File outputFile) throws SQLException {
        try (Connection conn = MysqlConnection.getConnection()) {
            return xuatThongBaoThu(kyThuId, outputFile, conn);
        }
    }

    boolean xuatThongBaoThu(int kyThuId, File outputFile, Connection conn) throws SQLException {
        int userId = requireBqtUser("Bạn không có quyền xuất thông báo thu");
        if (kyThuId <= 0 || outputFile == null) {
            throw new IllegalArgumentException("Kỳ thu hoặc tệp xuất không hợp lệ");
        }
        if (!conn.getAutoCommit()) {
            throw new IllegalStateException("Cần kết nối riêng chưa mở giao dịch");
        }
        KyThu kyThu;
        try (PreparedStatement ps = conn.prepareStatement("""
                SELECT id, thang, nam, han_nop, ngay_lap, nguoi_lap_id, ghi_chu
                FROM ky_thu WHERE id = ?
                """)) {
            ps.setInt(1, kyThuId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Không tìm thấy kỳ thu");
                kyThu = mapKyThu(rs);
            }
        }

        Map<Integer, String> cotKhoanThu = new LinkedHashMap<>();
        Map<Integer, List<String>> thongTinHo = new LinkedHashMap<>();
        Map<Integer, Map<Integer, BigDecimal>> tienTheoHo = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement("""
                SELECT p.ho_khau_id, p.khoan_thu_id, p.so_tien_phai_nop,
                       h.ma_can_ho, h.ten_chu_ho, k.ten_khoan_thu
                FROM phieu_thu p
                JOIN ho_khau h ON h.id = p.ho_khau_id
                JOIN khoan_thu k ON k.id = p.khoan_thu_id
                WHERE p.ky_thu_id = ?
                ORDER BY h.ma_can_ho, h.id, p.khoan_thu_id
                """)) {
            ps.setInt(1, kyThuId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int hoId = rs.getInt("ho_khau_id");
                    int khoanThuId = rs.getInt("khoan_thu_id");
                    thongTinHo.putIfAbsent(hoId, List.of(rs.getString("ma_can_ho"), rs.getString("ten_chu_ho")));
                    cotKhoanThu.putIfAbsent(khoanThuId, rs.getString("ten_khoan_thu"));
                    tienTheoHo.computeIfAbsent(hoId, id -> new LinkedHashMap<>())
                            .put(khoanThuId, rs.getBigDecimal("so_tien_phai_nop"));
                }
            }
        }
        if (thongTinHo.isEmpty()) {
            throw new IllegalStateException("Kỳ thu chưa có phiếu để xuất");
        }

        List<String> tieuDeCot = new ArrayList<>(List.of("Mã căn hộ", "Chủ hộ"));
        tieuDeCot.addAll(cotKhoanThu.values());
        tieuDeCot.addAll(List.of("Tổng phải nộp (VNĐ)", "Hạn nộp"));
        String hanNop = kyThu.getHanNop().format(DINH_DANG_NGAY);
        NumberFormat dinhDangTien = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        List<List<String>> duLieu = new ArrayList<>();
        for (Map.Entry<Integer, List<String>> ho : thongTinHo.entrySet()) {
            List<String> dong = new ArrayList<>(ho.getValue());
            Map<Integer, BigDecimal> tienTheoKhoan = tienTheoHo.get(ho.getKey());
            BigDecimal tong = BigDecimal.ZERO;
            for (int khoanThuId : cotKhoanThu.keySet()) {
                BigDecimal tien = tienTheoKhoan.getOrDefault(khoanThuId, BigDecimal.ZERO);
                dong.add(dinhDangTien.format(tien));
                tong = tong.add(tien);
            }
            dong.add(dinhDangTien.format(tong));
            dong.add(hanNop);
            duLieu.add(dong);
        }
        String tieuDe = "THÔNG BÁO THU PHÍ KỲ " + kyThu.getThang() + "/" + kyThu.getNam();
        return luuThongBaoThu(conn, userId, kyThuId, outputFile, tieuDe, tieuDeCot, duLieu);
    }

    private boolean luuThongBaoThu(Connection conn, int userId, int kyThuId, File outputFile,
                                   String tieuDe, List<String> cot, List<List<String>> duLieu)
            throws SQLException {
        Path dich = outputFile.toPath().toAbsolutePath().normalize();
        if (dich.getParent() == null) throw new IllegalArgumentException("Đường dẫn xuất không hợp lệ");
        Path tam;
        try {
            tam = Files.createTempFile(dich.getParent(), ".bluemoon-thong-bao-", ".xlsx");
        } catch (IOException e) {
            return false;
        }

        try {
            if (!ExcelExporter.exportTable(tieuDe, cot, duLieu, tam.toFile())) return false;
            conn.setAutoCommit(false);
            try {
                auditLogService.log(conn, userId, AuditLogService.ACTION_EXPORT,
                        "ky_thu", kyThuId, null, null, "Xuất thông báo thu");
                try {
                    Files.move(tam, dich, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(tam, dich, StandardCopyOption.REPLACE_EXISTING);
                }
                conn.commit();
                return true;
            } catch (IOException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    rollbackError.addSuppressed(e);
                    throw rollbackError;
                }
                return false;
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        } finally {
            try {
                Files.deleteIfExists(tam);
            } catch (IOException e) {
                tam.toFile().deleteOnExit();
            }
        }
    }
}
