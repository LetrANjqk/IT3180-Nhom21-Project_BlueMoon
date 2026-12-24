import models.BienDongNhanKhau;
import models.HoKhau;
import models.NhanKhau;
import models.User;
import services.HoKhauService;
import services.NhanKhauService;
import services.NhanKhauService.BaoCaoNhanKhauSummary;
import services.NhanKhauService.BienDongView;
import utils.MysqlConnection;
import utils.SessionManager;

import java.io.File;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Kiểm thử tích hợp UC06 (Biến động nhân khẩu) & UC07 (Báo cáo nhân khẩu / Xuất Excel).
 * Tự dọn sạch toàn bộ bản ghi test (kể cả audit_log bao_cao_nhan_khau) và tệp .xlsx tạm sau khi chạy.
 */
public class E2R2BienDongBaoCaoTest {
    private static int pass = 0;
    private static int total = 0;

    public static void main(String[] args) {
        HoKhauService hoKhauService = new HoKhauService();
        NhanKhauService nhanKhauService = new NhanKhauService();

        String testMaCanHo = "R2T-" + (System.currentTimeMillis() % 100000);
        Integer hoKhauId = null;
        Integer chuHoId = null;
        Integer conId = null;
        Integer tamTruMoiId = null;
        int maxAuditLogIdBefore = getMaxAuditLogId();

        File tmpExcel = new File("test_e2_r2_baocao.xlsx");

        try {
            // T1: THU_QUY bị chặn ở tầng Service
            setUser(3, "thu_quy", "THU_QUY");
            assertThrows("R2-01: THU_QUY bị chặn ở UC06 getBienDongHistory",
                    SecurityException.class, () -> nhanKhauService.getBienDongHistory(null, "ALL", null, null));
            assertThrows("R2-02: THU_QUY bị chặn ở UC07 getBaoCaoNhanKhau",
                    SecurityException.class, () -> nhanKhauService.getBaoCaoNhanKhau("ALL"));

            // Chuyển sang THANH_VIEN_BQT (id=2 theo seed)
            setUser(2, "bqt_member", "THANH_VIEN_BQT");

            // T2: Tạo hộ & Chủ hộ để test
            HoKhau hk = new HoKhau();
            hk.setMaCanHo(testMaCanHo);
            hk.setTenChuHo("Chủ Hộ R2");
            hk.setDienTich(new BigDecimal("68.50"));
            hk.setSoDienThoai("0901234567");
            hk.setNgayLap(LocalDate.now());
            hk.setTrangThai("DANG_O");
            hoKhauId = hoKhauService.createHoKhau(hk);

            NhanKhau chuHo = new NhanKhau();
            chuHo.setHoKhauId(hoKhauId);
            chuHo.setHoTen("Lê Chủ Hộ");
            chuHo.setNgaySinh(LocalDate.of(1988, 3, 15));
            chuHo.setGioiTinh("NAM");
            chuHo.setCccd("990000000201");
            chuHo.setQuanHeChuHo("Chủ hộ");
            chuHo.setTrangThai("THUONG_TRU");
            chuHoId = nhanKhauService.createNhanKhau(chuHo);

            // T3: Chặn ngày không hợp lệ ở recordBienDong, getBienDongHistory, getBaoCaoNhanKhau
            BienDongNhanKhau badDate = new BienDongNhanKhau();
            badDate.setNhanKhauId(chuHoId);
            badDate.setLoaiBienDong("TAM_VANG");
            badDate.setTuNgay(LocalDate.of(2026, 12, 10));
            badDate.setDenNgay(LocalDate.of(2026, 12, 1));
            assertThrows("R2-03a: Chặn den_ngay < tu_ngay ở recordBienDong",
                    IllegalArgumentException.class, () -> nhanKhauService.recordBienDong(badDate, null, null));
            assertThrows("R2-03b: Chặn den_ngay < tu_ngay ở getBienDongHistory",
                    IllegalArgumentException.class,
                    () -> nhanKhauService.getBienDongHistory(null, "ALL", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1)));
            assertThrows("R2-03c: Chặn den_ngay < tu_ngay ở getBaoCaoNhanKhau",
                    IllegalArgumentException.class,
                    () -> nhanKhauService.getBaoCaoNhanKhau("ALL", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1)));

            // Chặn gọi nhầm SINH_MOI / CHUYEN_DEN vào recordBienDong
            BienDongNhanKhau wrongMethod = new BienDongNhanKhau();
            wrongMethod.setNhanKhauId(chuHoId);
            wrongMethod.setLoaiBienDong("SINH_MOI");
            wrongMethod.setTuNgay(LocalDate.now());
            assertThrows("R2-03d: Chặn gọi SINH_MOI ở recordBienDong (nhân khẩu đã có)",
                    IllegalArgumentException.class, () -> nhanKhauService.recordBienDong(wrongMethod, null, null));

            // T4: UC06 thêm nhân khẩu mới qua SINH_MOI & TAM_TRU người mới
            NhanKhau con = new NhanKhau();
            con.setHoKhauId(hoKhauId);
            con.setHoTen("Lê Thành Viên");
            con.setNgaySinh(LocalDate.of(2024, 1, 1));
            con.setGioiTinh("NU");
            con.setCccd(null);
            con.setQuanHeChuHo("Con");
            BienDongNhanKhau bdSinh = new BienDongNhanKhau();
            bdSinh.setLoaiBienDong("SINH_MOI");
            bdSinh.setTuNgay(LocalDate.now());
            bdSinh.setLyDo("Test UC06 sinh mới");
            int bdSinhId = nhanKhauService.recordBienDongNhanKhauMoi(con, bdSinh);
            conId = con.getId();
            assertTrue("R2-04a: recordBienDongNhanKhauMoi (SINH_MOI) tạo cả NK lẫn biến động", bdSinhId > 0 && conId > 0);

            NhanKhau khachTamTru = new NhanKhau();
            khachTamTru.setHoKhauId(hoKhauId);
            khachTamTru.setHoTen("Phạm Tạm Trú Mới");
            khachTamTru.setNgaySinh(LocalDate.of(2000, 7, 20));
            khachTamTru.setGioiTinh("NAM");
            khachTamTru.setCccd("990000000203");
            khachTamTru.setQuanHeChuHo("Tạm trú");
            BienDongNhanKhau bdTamTru = new BienDongNhanKhau();
            bdTamTru.setLoaiBienDong("TAM_TRU");
            bdTamTru.setTuNgay(LocalDate.now());
            bdTamTru.setDenNgay(LocalDate.now().plusMonths(3));
            bdTamTru.setNoiDenDi("Bắc Ninh");
            bdTamTru.setLyDo("Test tạm trú người ngoài");
            int bdTamTruId = nhanKhauService.recordBienDongNhanKhauMoi(khachTamTru, bdTamTru);
            tamTruMoiId = khachTamTru.getId();
            assertTrue("R2-04b: recordBienDongNhanKhauMoi (TAM_TRU người mới) thành công",
                    bdTamTruId > 0 && tamTruMoiId > 0);

            // T5: Chủ hộ CHUYEN_DI bắt buộc chọn Chủ hộ thay thế + chặn lặp lại trên người đã KHONG_CON_CU_TRU
            BienDongNhanKhau bdChuyenDi = new BienDongNhanKhau();
            bdChuyenDi.setNhanKhauId(chuHoId);
            bdChuyenDi.setLoaiBienDong("CHUYEN_DI");
            bdChuyenDi.setTuNgay(LocalDate.now());
            bdChuyenDi.setNoiDenDi("TP. Hải Phòng");
            assertThrows("R2-05: Chủ hộ CHUYEN_DI thiếu người thay thế phải ném lỗi",
                    IllegalStateException.class, () -> nhanKhauService.recordBienDong(bdChuyenDi, null, null));

            int bdCdId = nhanKhauService.recordBienDong(bdChuyenDi, conId, "Khác");
            HoKhau afterLeave = hoKhauService.getHoKhauById(hoKhauId);
            assertTrue("R2-06a: Chủ hộ CHUYEN_DI đổi chủ hộ và đồng bộ ten_chu_ho",
                    bdCdId > 0 && "Lê Thành Viên".equals(afterLeave.getTenChuHo()));

            assertThrows("R2-06b: Chặn CHUYEN_DI lặp lại trên nhân khẩu đã KHONG_CON_CU_TRU",
                    IllegalStateException.class, () -> nhanKhauService.recordBienDong(bdChuyenDi, null, null));

            // T6: UC06 history + UC07 summary có lọc ngày + Export Excel UTF-8
            List<BienDongView> history = nhanKhauService.getBienDongHistory(hoKhauId, "ALL", null, null);
            BaoCaoNhanKhauSummary summaryAll = nhanKhauService.getBaoCaoNhanKhau("DANG_CU_TRU");
            BaoCaoNhanKhauSummary summaryToday = nhanKhauService.getBaoCaoNhanKhau("DANG_CU_TRU", LocalDate.now(), LocalDate.now());
            BaoCaoNhanKhauSummary summaryEmpty = nhanKhauService.getBaoCaoNhanKhau("DANG_CU_TRU",
                    LocalDate.of(2010, 1, 1), LocalDate.of(2010, 1, 2));
            assertTrue("R2-07a: Lịch sử biến động >= 3 & tổng hợp báo cáo thành công",
                    history.size() >= 3 && summaryAll.getTongHoDangO() > 0);
            assertTrue("R2-07b: Lọc báo cáo UC07 theo khoảng ngày hoạt động đúng",
                    summaryToday.getDanhSachChiTiet().size() >= 2 && summaryEmpty.getDanhSachChiTiet().isEmpty());

            boolean exported = nhanKhauService.exportBaoCaoNhanKhau("DANG_CU_TRU", LocalDate.now(), LocalDate.now(), tmpExcel);
            assertTrue("R2-08: Xuất Excel UTF-8 (có khoảng ngày) thành công",
                    exported && tmpExcel.exists() && tmpExcel.length() > 0);
        } catch (Exception e) {
            total++;
            System.out.println("[FAIL] Lỗi ngoài dự kiến: " + e.getMessage());
            e.printStackTrace();
        } finally {
            if (tmpExcel.exists()) {
                tmpExcel.delete();
            }
            cleanup(hoKhauId, chuHoId, conId, tamTruMoiId, maxAuditLogIdBefore);
        }

        System.out.println("=== KẾT QUẢ E2 R2 TEST: " + pass + "/" + total + " [PASS] ===");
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

    private static int getMaxAuditLogId() {
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COALESCE(MAX(id), 0) FROM audit_log");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            return 0;
        }
    }

    private static void cleanup(Integer hoKhauId, Integer nk1, Integer nk2, Integer nk3, int maxAuditLogIdBefore) {
        try (Connection conn = MysqlConnection.getConnection()) {
            conn.setAutoCommit(false);
            if (hoKhauId != null) {
                exec(conn, "DELETE FROM audit_log WHERE doi_tuong = 'bien_dong_nhan_khau' AND doi_tuong_id IN (SELECT id FROM bien_dong_nhan_khau WHERE ho_khau_id = ?)", hoKhauId);
                exec(conn, "DELETE FROM bien_dong_nhan_khau WHERE ho_khau_id = ?", hoKhauId);
                if (nk1 != null) exec(conn, "DELETE FROM audit_log WHERE doi_tuong = 'nhan_khau' AND doi_tuong_id = ?", nk1);
                if (nk2 != null) exec(conn, "DELETE FROM audit_log WHERE doi_tuong = 'nhan_khau' AND doi_tuong_id = ?", nk2);
                if (nk3 != null) exec(conn, "DELETE FROM audit_log WHERE doi_tuong = 'nhan_khau' AND doi_tuong_id = ?", nk3);
                exec(conn, "DELETE FROM audit_log WHERE doi_tuong = 'ho_khau' AND doi_tuong_id = ?", hoKhauId);
                exec(conn, "DELETE FROM audit_log WHERE doi_tuong = 'bao_cao_nhan_khau' AND id > ?", maxAuditLogIdBefore);
                exec(conn, "DELETE FROM nhan_khau WHERE ho_khau_id = ?", hoKhauId);
                exec(conn, "DELETE FROM ho_khau WHERE id = ?", hoKhauId);
            }
            conn.commit();
        } catch (SQLException e) {
            System.out.println("[WARN] Dọn dữ liệu test gặp lỗi: " + e.getMessage());
        }
    }

    private static void exec(Connection conn, String sql, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private static void assertTrue(String label, boolean cond) {
        total++;
        if (cond) {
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
