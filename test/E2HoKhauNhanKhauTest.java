import models.HoKhau;
import models.NhanKhau;
import models.User;
import services.HoKhauService;
import services.NhanKhauService;
import utils.MysqlConnection;
import utils.SessionManager;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Kiểm thử tích hợp UC04–UC05 (E2 Release 1) theo yêu cầu review:
 * - T1: Phân quyền RBAC chặn THU_QUY ở cả HoKhauService & NhanKhauService.
 * - T2: Validation UC04 (độ dài maCanHo <= 20, tenChuHo <= 100, dienTich <= 2 số lẻ DECIMAL(10,2))
 *       và validation UC05 (chặn KHONG_CON_CU_TRU).
 * - T3: Chặn trùng mã căn hộ DANG_O.
 * - T4: Đồng bộ ho_khau.ten_chu_ho khi thêm/sửa tên Chủ hộ.
 * - T5: Đổi chủ hộ (changeChuHo) đồng bộ đúng ho_khau.ten_chu_ho.
 * - T6: Tái sử dụng bản ghi CCCD cũ đang ở trạng thái KHONG_CON_CU_TRU.
 *
 * Tự động dọn sạch các bản ghi test trong khối finally.
 */
public class E2HoKhauNhanKhauTest {
    private static int pass = 0;
    private static int total = 0;

    public static void main(String[] args) {
        HoKhauService hoKhauService = new HoKhauService();
        NhanKhauService nhanKhauService = new NhanKhauService();

        String testMaCanHo = "TST-" + (System.currentTimeMillis() % 100000);
        String testCccdChuHo = "990000000101";
        String testCccdThanhVien = "990000000102";

        Integer hoKhauId = null;
        Integer chuHoId = null;
        Integer thanhVienId = null;

        try {
            // T1: Phân quyền chặn THU_QUY
            setUser(3, "thu_quy", "THU_QUY");
            assertThrows("T1a: THU_QUY bị chặn ở HoKhauService.getAllHoKhau",
                    SecurityException.class, hoKhauService::getAllHoKhau);
            assertThrows("T1b: THU_QUY bị chặn ở NhanKhauService.getNhanKhauByHo",
                    SecurityException.class, () -> nhanKhauService.getNhanKhauByHo(1));

            // Chuyển sang tài khoản THANH_VIEN_BQT (id=2 theo seed)
            setUser(2, "bqt_member", "THANH_VIEN_BQT");

            // T2: Validation chặt tầng Service
            HoKhau badLen = buildHoKhau("A".repeat(21), "Nguyễn Văn Test", new BigDecimal("60.50"), null);
            assertThrows("T2a: Chặn maCanHo > 20 ký tự",
                    IllegalArgumentException.class, () -> hoKhauService.createHoKhau(badLen));

            HoKhau badName = buildHoKhau(testMaCanHo, "N".repeat(101), new BigDecimal("60.50"), null);
            assertThrows("T2b: Chặn tenChuHo > 100 ký tự",
                    IllegalArgumentException.class, () -> hoKhauService.createHoKhau(badName));

            HoKhau badScale = buildHoKhau(testMaCanHo, "Nguyễn Văn Test", new BigDecimal("60.555"), null);
            assertThrows("T2c: Chặn dienTich quá 2 chữ số thập phân",
                    IllegalArgumentException.class, () -> hoKhauService.createHoKhau(badScale));

            // T3: Tạo hộ hợp lệ (SĐT để trống hợp lệ) + chặn trùng mã căn hộ DANG_O
            HoKhau hk = buildHoKhau(testMaCanHo, "Chủ Hộ Ban Đầu", new BigDecimal("72.50"), null);
            hoKhauId = hoKhauService.createHoKhau(hk);
            assertTrue("T3a: Tạo hộ mới thành công (SĐT null hợp lệ)", hoKhauId > 0);

            HoKhau dup = buildHoKhau(testMaCanHo, "Hộ Trùng", new BigDecimal("50.00"), "0912345678");
            assertThrows("T3b: Chặn trùng mã căn hộ đang ở (DANG_O)",
                    IllegalArgumentException.class, () -> hoKhauService.createHoKhau(dup));

            // T2d: Chặn trạng thái KHONG_CON_CU_TRU khi tạo nhân khẩu
            NhanKhau badStatus = buildNhanKhau(hoKhauId, "Trạng Thái Sai", testCccdChuHo, "Chủ hộ", "KHONG_CON_CU_TRU");
            assertThrows("T2d: Chặn truyền trạng thái KHONG_CON_CU_TRU ở UC05",
                    IllegalArgumentException.class, () -> nhanKhauService.createNhanKhau(badStatus));

            // T4: Thêm Chủ hộ & sửa tên Chủ hộ -> đồng bộ ho_khau.ten_chu_ho
            NhanKhau chuHo = buildNhanKhau(hoKhauId, "Nguyễn Văn An", testCccdChuHo, "Chủ hộ", "THUONG_TRU");
            chuHoId = nhanKhauService.createNhanKhau(chuHo);
            HoKhau afterCreateHead = hoKhauService.getHoKhauById(hoKhauId);
            assertTrue("T4a: Thêm nhân khẩu Chủ hộ đồng bộ ho_khau.ten_chu_ho",
                    "Nguyễn Văn An".equals(afterCreateHead.getTenChuHo()));

            NhanKhau chuHoEdit = buildNhanKhau(hoKhauId, "Nguyễn Văn An Mới", testCccdChuHo, "Chủ hộ", "THUONG_TRU");
            chuHoEdit.setId(chuHoId);
            nhanKhauService.updateNhanKhau(chuHoEdit);
            HoKhau afterEditHead = hoKhauService.getHoKhauById(hoKhauId);
            assertTrue("T4b: Sửa tên Chủ hộ đồng bộ ho_khau.ten_chu_ho",
                    "Nguyễn Văn An Mới".equals(afterEditHead.getTenChuHo()));

            // T5: Thêm thành viên & đổi chủ hộ -> đồng bộ ho_khau.ten_chu_ho
            NhanKhau tv = buildNhanKhau(hoKhauId, "Trần Thị Bình", testCccdThanhVien, "Vợ/Chồng", "THUONG_TRU");
            thanhVienId = nhanKhauService.createNhanKhau(tv);
            nhanKhauService.changeChuHo(hoKhauId, thanhVienId, "Chồng");
            HoKhau afterSwap = hoKhauService.getHoKhauById(hoKhauId);
            assertTrue("T5: Đổi chủ hộ đồng bộ ho_khau.ten_chu_ho sang Trần Thị Bình",
                    "Trần Thị Bình".equals(afterSwap.getTenChuHo()));

            // T6: Tái sử dụng CCCD của bản ghi KHONG_CON_CU_TRU
            markInactiveForTest(chuHoId);
            NhanKhau reused = buildNhanKhau(hoKhauId, "Nguyễn Văn An Quay Lại", testCccdChuHo, "Con", "THUONG_TRU");
            int reusedId = nhanKhauService.createNhanKhau(reused);
            List<NhanKhau> currentList = nhanKhauService.getNhanKhauByHo(hoKhauId);
            boolean foundReused = currentList.stream().anyMatch(nk -> nk.getId() == reusedId && "Nguyễn Văn An Quay Lại".equals(nk.getHoTen()));
            assertTrue("T6: Tái sử dụng đúng bản ghi CCCD cũ (ID=" + chuHoId + " -> " + reusedId + ")",
                    reusedId == chuHoId && foundReused);
        } catch (Exception e) {
            total++;
            System.out.println("[FAIL] Lỗi ngoài dự kiến: " + e.getMessage());
            e.printStackTrace();
        } finally {
            cleanupTestData(hoKhauId, chuHoId, thanhVienId);
        }

        System.out.println("=== KẾT QUẢ E2 UC04–UC05 TEST: " + pass + "/" + total + " [PASS] ===");
        if (pass != total) {
            System.exit(1);
        }
    }

    private static void setUser(int id, String username, String role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setRole(role);
        SessionManager.setCurrentUser(u);
    }

    private static HoKhau buildHoKhau(String maCanHo, String tenChuHo, BigDecimal dienTich, String sdt) {
        HoKhau hk = new HoKhau();
        hk.setMaCanHo(maCanHo);
        hk.setTenChuHo(tenChuHo);
        hk.setDienTich(dienTich);
        hk.setSoDienThoai(sdt);
        hk.setNgayLap(LocalDate.now());
        hk.setTrangThai("DANG_O");
        return hk;
    }

    private static NhanKhau buildNhanKhau(int hoKhauId, String hoTen, String cccd, String quanHe, String trangThai) {
        NhanKhau nk = new NhanKhau();
        nk.setHoKhauId(hoKhauId);
        nk.setHoTen(hoTen);
        nk.setNgaySinh(LocalDate.of(1992, 5, 10));
        nk.setGioiTinh("NAM");
        nk.setCccd(cccd);
        nk.setQuanHeChuHo(quanHe);
        nk.setNgheNghiep("Kỹ sư");
        nk.setTrangThai(trangThai);
        return nk;
    }

    private static void markInactiveForTest(int nhanKhauId) throws SQLException {
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE nhan_khau SET trang_thai = 'KHONG_CON_CU_TRU', quan_he_chu_ho = 'Khác' WHERE id = ?")) {
            ps.setInt(1, nhanKhauId);
            ps.executeUpdate();
        }
    }

    private static void cleanupTestData(Integer hoKhauId, Integer nk1, Integer nk2) {
        try (Connection conn = MysqlConnection.getConnection()) {
            conn.setAutoCommit(false);
            if (nk1 != null) deleteById(conn, "audit_log", "doi_tuong = 'nhan_khau' AND doi_tuong_id = ?", nk1);
            if (nk2 != null) deleteById(conn, "audit_log", "doi_tuong = 'nhan_khau' AND doi_tuong_id = ?", nk2);
            if (hoKhauId != null) {
                deleteById(conn, "audit_log", "doi_tuong = 'ho_khau' AND doi_tuong_id = ?", hoKhauId);
                deleteById(conn, "nhan_khau", "ho_khau_id = ?", hoKhauId);
                deleteById(conn, "ho_khau", "id = ?", hoKhauId);
            }
            conn.commit();
        } catch (SQLException e) {
            System.out.println("[WARN] Dọn dữ liệu test gặp lỗi: " + e.getMessage());
        }
    }

    private static void deleteById(Connection conn, String table, String where, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM " + table + " WHERE " + where)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private static void assertTrue(String label, boolean condition) {
        total++;
        if (condition) {
            pass++;
            System.out.println("[PASS] " + label);
        } else {
            System.out.println("[FAIL] " + label);
        }
    }

    private static void assertThrows(String label, Class<? extends Throwable> expected, Runnable action) {
        total++;
        try {
            action.run();
            System.out.println("[FAIL] " + label + " (không ném " + expected.getSimpleName() + ")");
        } catch (Throwable ex) {
            if (expected.isInstance(ex)) {
                pass++;
                System.out.println("[PASS] " + label);
            } else {
                System.out.println("[FAIL] " + label + " (nhận " + ex.getClass().getSimpleName() + ": " + ex.getMessage() + ")");
            }
        }
    }
}
