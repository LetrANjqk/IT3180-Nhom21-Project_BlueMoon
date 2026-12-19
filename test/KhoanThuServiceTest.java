import models.KhoanThu;
import services.KhoanThuService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.sql.SQLException;
import java.util.List;
import utils.MysqlConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Types;
import utils.SessionManager;
import models.User;
public class KhoanThuServiceTest {

    public static void main(String[] args) throws SQLException {

        KhoanThuService service = new KhoanThuService();

        List<KhoanThu> danhSach = service.getAllKhoanThu();

        System.out.println("=== DANH SACH KHOAN THU ===");

        for (KhoanThu kt : danhSach) {

            System.out.println("------------------------");
            System.out.println("ID: " + kt.getId());
            System.out.println("Ma: " + kt.getMaKhoanThu());
            System.out.println("Ten: " + kt.getTenKhoanThu());
            System.out.println("Loai: " + kt.getLoaiKhoanThu());
            System.out.println("Don gia: " + kt.getDonGia());
            System.out.println("Trang thai: " + kt.getTrangThai());
        }

        System.out.println("------------------------");
        System.out.println("Tong so khoan thu: " + danhSach.size());
        // TEST 2: Tim khoan thu theo ID
        System.out.println("\n=== TEST TIM THEO ID ===");

        KhoanThu ketQua = service.getKhoanThuById(2);

        if (ketQua != null) {

            System.out.println("ID: " + ketQua.getId());
            System.out.println("Ma: " + ketQua.getMaKhoanThu());
            System.out.println("Ten: " + ketQua.getTenKhoanThu());
            System.out.println("Don gia: " + ketQua.getDonGia());

        } else {
            System.out.println("Khong tim thay khoan thu");
        }

// TEST 3: Tim ID khong ton tai
        System.out.println("\n=== TEST ID KHONG TON TAI ===");

        KhoanThu khongTonTai = service.getKhoanThuById(999);

        if (khongTonTai == null) {
            System.out.println("[PASS] Khong tim thay ID 999");
        } else {
            System.out.println("[FAIL] ID 999 da ton tai");
        }
        // TEST 4: Kiem tra trung ma
        System.out.println("\n=== TEST TRUNG MA ===");

        if (!danhSach.isEmpty()) {

            String maDaCo = danhSach.get(0).getMaKhoanThu();

            boolean trungMa = service.isMaKhoanThuExists(maDaCo);

            System.out.println("Ma dang kiem tra: " + maDaCo);

            if (trungMa) {
                System.out.println("[PASS] Phat hien trung ma");
            } else {
                System.out.println("[FAIL] Khong phat hien trung ma");
            }
        }

// TEST 5: Ma chua ton tai
        boolean maMoi = service.isMaKhoanThuExists("TEST_NEW_999");

        if (!maMoi) {
            System.out.println("[PASS] Ma moi chua ton tai");
        } else {
            System.out.println("[FAIL] Ma test da ton tai");
        }

// TEST 6: Kiem tra trung ten
        System.out.println("\n=== TEST TRUNG TEN ===");

        if (!danhSach.isEmpty()) {

            String tenDaCo = danhSach.get(0).getTenKhoanThu();

            boolean trungTen = service.isTenKhoanThuExists(tenDaCo);

            System.out.println("Ten dang kiem tra: " + tenDaCo);

            if (trungTen) {
                System.out.println("[PASS] Phat hien trung ten");
            } else {
                System.out.println("[FAIL] Khong phat hien trung ten");
            }
        }

// TEST 7: Ten chua ton tai
        boolean tenMoi = service.isTenKhoanThuExists(
                "Khoan thu thu nghiem 999"
        );

        if (!tenMoi) {
            System.out.println("[PASS] Ten moi chua ton tai");
        } else {
            System.out.println("[FAIL] Ten test da ton tai");
        }
        // TEST 8: Khoan thu hop le
        System.out.println("\n=== TEST VALIDATION ===");

        KhoanThu ktMoi = new KhoanThu();

        ktMoi.setMaKhoanThu("PVS");
        ktMoi.setTenKhoanThu("Phí vệ sinh chung cư");
        ktMoi.setLoaiKhoanThu("BAT_BUOC");
        ktMoi.setDonGia(new BigDecimal("2000"));
        ktMoi.setNgayHieuLuc(LocalDate.of(2026, 12, 1));
        ktMoi.setTrangThai("DANG_AP_DUNG");

        try {
            service.validateKhoanThuBatBuoc(ktMoi);

            System.out.println("[PASS] Du lieu hop le");

        } catch (IllegalArgumentException e) {

            System.out.println("[FAIL] " + e.getMessage());
        }


// TEST 9: Don gia am
        ktMoi.setDonGia(new BigDecimal("-5000"));

        try {
            service.validateKhoanThuBatBuoc(ktMoi);

            System.out.println("[FAIL] Chap nhan don gia am");

        } catch (IllegalArgumentException e) {

            System.out.println("[PASS] " + e.getMessage());
        }


// TEST 10: Don gia bang 0
        ktMoi.setDonGia(BigDecimal.ZERO);

        try {
            service.validateKhoanThuBatBuoc(ktMoi);

            System.out.println("[FAIL] Chap nhan don gia bang 0");

        } catch (IllegalArgumentException e) {

            System.out.println("[PASS] " + e.getMessage());
        }


// TEST 11: Ma khoan thu qua dai
        ktMoi.setDonGia(new BigDecimal("2000"));
        ktMoi.setMaKhoanThu("KT-123456789012345678");

        try {
            service.validateKhoanThuBatBuoc(ktMoi);

            System.out.println("[FAIL] Chap nhan ma qua dai");

        } catch (IllegalArgumentException e) {

            System.out.println("[PASS] " + e.getMessage());
        }


// TEST 12: Ngay ket thuc sai
        ktMoi.setMaKhoanThu("PVS");
        ktMoi.setNgayKetThuc(LocalDate.of(2026, 11, 30));

        try {
            service.validateKhoanThuBatBuoc(ktMoi);

            System.out.println("[FAIL] Chap nhan ngay ket thuc sai");

        } catch (IllegalArgumentException e) {

            System.out.println("[PASS] " + e.getMessage());
        }
        // TEST 13: INSERT va ROLLBACK
        System.out.println("\n=== TEST INSERT VA ROLLBACK ===");

// Khoi phuc du lieu hop le sau TEST 12
        ktMoi.setNgayKetThuc(null);
        ktMoi.setMoTa("Thu phí vệ sinh hàng tháng");

// Kiem tra du lieu dau vao
        service.validateKhoanThuBatBuoc(ktMoi);

        try (Connection conn = MysqlConnection.getConnection()) {

            // Tao bang tam co cau truc giong khoan_thu
            try (Statement st = conn.createStatement()) {

                st.executeUpdate(
                        "CREATE TEMPORARY TABLE kt_test LIKE khoan_thu"
                );
            }

            // Tat che do tu dong commit
            conn.setAutoCommit(false);

            String sql = """
        INSERT INTO kt_test (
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

            try {

                try (PreparedStatement ps = conn.prepareStatement(
                        sql, Statement.RETURN_GENERATED_KEYS)) {

                    ps.setString(1, ktMoi.getMaKhoanThu());
                    ps.setString(2, ktMoi.getTenKhoanThu());
                    ps.setString(3, "BAT_BUOC");
                    ps.setBigDecimal(4, ktMoi.getDonGia());
                    ps.setObject(5, ktMoi.getNgayHieuLuc());

                    if (ktMoi.getNgayKetThuc() == null) {
                        ps.setNull(6, Types.DATE);
                    } else {
                        ps.setObject(6, ktMoi.getNgayKetThuc());
                    }

                    ps.setString(7, "DANG_AP_DUNG");
                    ps.setString(8, ktMoi.getMoTa());

                    int soDong = ps.executeUpdate();

                    System.out.println("So dong da them: " + soDong);

                    if (soDong != 1) {
                        throw new SQLException(
                                "Them khoan thu khong thanh cong"
                        );
                    }

                    // Lay ID vua tao
                    try (ResultSet keys = ps.getGeneratedKeys()) {

                        if (keys.next()) {

                            int idMoi = keys.getInt(1);

                            System.out.println("ID vua tao: " + idMoi);

                        } else {

                            throw new SQLException(
                                    "Khong lay duoc ID vua tao"
                            );
                        }
                    }
                }

                // Kiem tra so dong truoc rollback
                try (
                        PreparedStatement ps = conn.prepareStatement(
                                "SELECT COUNT(*) FROM kt_test"
                        );
                        ResultSet rs = ps.executeQuery()
                ) {

                    if (rs.next()) {
                        System.out.println(
                                "Truoc rollback: " + rs.getInt(1)
                        );

                        if (rs.getInt(1) != 1) {
                            throw new SQLException(
                                    "So dong truoc rollback khong dung"
                            );
                        }
                    }
                }

            } finally {

                // Luon hoan tac du lieu thu nghiem
                conn.rollback();

                System.out.println("Da rollback");
            }

            // Kiem tra so dong sau rollback
            try (
                    PreparedStatement ps = conn.prepareStatement(
                            "SELECT COUNT(*) FROM kt_test"
                    );
                    ResultSet rs = ps.executeQuery()
            ) {

                if (rs.next()) {

                    int soDongConLai = rs.getInt(1);

                    System.out.println(
                            "Sau rollback: " + soDongConLai
                    );

                    if (soDongConLai == 0) {

                        System.out.println(
                                "[PASS] INSERT va ROLLBACK thanh cong"
                        );

                    } else {

                        throw new SQLException(
                                "ROLLBACK khong thanh cong"
                        );
                    }
                }
            }
        }
        // TEST 14: Chua dang nhap
        System.out.println("\n=== TEST CHUA DANG NHAP ===");

        SessionManager.clearSession();

        try {

            service.createKhoanThuBatBuoc(ktMoi, 1);

            System.out.println(
                    "[FAIL] Cho phep tao khoan thu khi chua dang nhap"
            );

        } catch (IllegalStateException e) {

            System.out.println("[PASS] " + e.getMessage());
        }
        // TEST 15: Sai ID nguoi thuc hien
        System.out.println("\n=== TEST SAI ID ===");

        User thuQuy = new User();

        thuQuy.setId(3);
        thuQuy.setUsername("thu_quy");
        thuQuy.setRole("THU_QUY");
        thuQuy.setTrangThai("HOAT_DONG");

        SessionManager.setCurrentUser(thuQuy);

        try {

            service.createKhoanThuBatBuoc(new KhoanThu(), 1);

            throw new AssertionError("Khong chan sai ID");

        } catch (SecurityException e) {

            if (!"Thông tin người thực hiện không hợp lệ"
                    .equals(e.getMessage())) {
                throw e;
            }

            System.out.println("[PASS] " + e.getMessage());

        } finally {

            SessionManager.clearSession();
        }
        // TEST 16: Sai vai tro
        System.out.println("\n=== TEST SAI VAI TRO ===");

        SessionManager.setCurrentUser(thuQuy);

        try {

            service.createKhoanThuBatBuoc(new KhoanThu(), 3);

            throw new AssertionError("Khong chan sai vai tro");

        } catch (SecurityException e) {

            if (!"Bạn không có quyền tạo khoản thu"
                    .equals(e.getMessage())) {
                throw e;
            }

            System.out.println("[PASS] " + e.getMessage());

        } finally {

            SessionManager.clearSession();
        }
        // TEST 17: Dung quyen thanh vien BQT
        System.out.println("\n=== TEST DUNG QUYEN ===");

        User thanhVien = new User();
        thanhVien.setId(2);
        thanhVien.setUsername("bqt_member");
        thanhVien.setRole("THANH_VIEN_BQT");
        thanhVien.setTrangThai("HOAT_DONG");
        SessionManager.setCurrentUser(thanhVien);

        try {

            KhoanThu ktRong = new KhoanThu();

            service.createKhoanThuBatBuoc(ktRong, 2);

            throw new AssertionError(
                    "Khoan thu rong lai duoc chap nhan"
            );

        } catch (IllegalArgumentException e) {

            if (!"Tên khoản thu không được để trống"
                    .equals(e.getMessage())) {
                throw e;
            }

            System.out.println("[PASS] Da vuot qua phan quyen");
            System.out.println("[PASS] " + e.getMessage());

        } finally {

            SessionManager.clearSession();
        }
    }

}
