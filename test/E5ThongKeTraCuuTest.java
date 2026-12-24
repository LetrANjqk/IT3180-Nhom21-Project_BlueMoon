import models.KyThu;
import models.User;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import services.AuthService;
import services.ThongKeService;
import services.ThongKeService.BienLaiTraCuuRow;
import services.ThongKeService.DashboardSummary;
import services.ThongKeService.HoKhauTraCuuRow;
import services.ThongKeService.NhanKhauTraCuuRow;
import services.ThongKeService.ThongKeTongHop;
import utils.MysqlConnection;
import utils.SessionManager;

import java.io.File;
import java.io.FileInputStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class E5ThongKeTraCuuTest {
    private static int pass = 0;
    private static int total = 0;

    public static void main(String[] args) {
        ThongKeService service = new ThongKeService();
        int maxAuditLogIdBefore = getMaxAuditLogId();
        File tmpThongKe = new File("test_e5_thongke.xlsx");
        File tmpTraCuu = new File("test_e5_tracuu.xlsx");

        try {
            // T1: Chặn chưa đăng nhập
            SessionManager.clearSession();
            assertThrows("E5-01: Chặn gọi getDashboardSummary khi chưa đăng nhập",
                    IllegalStateException.class, service::getDashboardSummary);
            assertThrows("E5-02: Chặn gọi getThongKe khi chưa đăng nhập",
                    IllegalStateException.class, () -> service.getThongKe(null, "ALL", null, null, null));

            // T2: NFR-006 — THU_QUY bị chặn tra cứu & xuất nhân khẩu nhưng vẫn xem được hộ & biên lai
            setUser(3, "thu_quy", AuthService.ROLE_THU_QUY);
            assertThrows("E5-03: THU_QUY bị chặn searchNhanKhau (NFR-006)",
                    SecurityException.class, () -> service.searchNhanKhau("", "ALL", "ALL"));
            assertThrows("E5-04: THU_QUY bị chặn exportTraCuuNhanKhau (NFR-006)",
                    SecurityException.class, () -> service.exportTraCuuNhanKhau(List.of(), tmpTraCuu));
            List<HoKhauTraCuuRow> hoThuQuy = service.searchHoKhau("", null, null, "ALL");
            assertTrue("E5-05: THU_QUY vẫn tra cứu được hộ gia đình", !hoThuQuy.isEmpty());

            // T3: Đối chiếu số liệu seed T11/2026 với tài khoản TRUONG_BQT
            setUser(1, "admin_bqt", AuthService.ROLE_TRUONG_BQT);
            List<KyThu> dsKy = service.getAllKyThu();
            KyThu ky11 = dsKy.stream()
                    .filter(k -> k.getThang() == 11 && k.getNam() == 2026)
                    .findFirst()
                    .orElse(null);
            assertTrue("E5-06: Tìm thấy kỳ thu mẫu 11/2026", ky11 != null);

            if (ky11 != null) {
                ThongKeTongHop tk = service.getThongKe(ky11.getId(), "ALL", null, null, null);
                assertTrue("E5-07: Tổng phải thu bắt buộc T11/2026 = 11.143.800",
                        eqMoney(tk.getTongPhaiThuBatBuoc(), "11143800"));
                assertTrue("E5-08: Tổng đã thu bắt buộc hợp lệ T11/2026 = 7.354.800 (loại DA_HUY)",
                        eqMoney(tk.getTongDaThuBatBuoc(), "7354800"));
                assertTrue("E5-09: Tổng còn thiếu bắt buộc T11/2026 = 3.789.000",
                        eqMoney(tk.getTongConThieuBatBuoc(), "3789000"));
                assertTrue("E5-10: Tổng quỹ tự nguyện T11/2026 = 1.000.000 (3 hộ)",
                        eqMoney(tk.getTongDaThuTuNguyen(), "1000000") && tk.getSoHoThamGiaTuNguyen() == 3);
                assertTrue("E5-11: Tổng thực thu toàn kỳ T11/2026 = 8.354.800 và 4 hộ chưa hoàn thành",
                        eqMoney(tk.getTongThucThuToanKy(), "8354800") && tk.getSoHoChuaHoanThanh() == 4);

                // T4: Tra cứu biên lai kỳ 11/2026 gồm cả tự nguyện và DA_HUY
                List<BienLaiTraCuuRow> blAll = service.searchBienLai("", ky11.getId(), null, "ALL");
                boolean hasTuNguyen = blAll.stream().anyMatch(r -> "BL-202611-0020".equals(r.getMaBienLai()));
                boolean hasDaHuy = blAll.stream().anyMatch(r -> "BL-202611-0021".equals(r.getMaBienLai()));
                assertTrue("E5-12: Tra cứu biên lai T11/2026 đủ cả tự nguyện & DA_HUY",
                        blAll.size() >= 21 && hasTuNguyen && hasDaHuy);

                // T5: Xuất Excel UC14 + đọc lại UTF-8 + kiểm tra Audit Log EXPORT
                boolean okTk = service.exportThongKe(tk, "Kỳ 11/2026", null, null, tmpThongKe);
                boolean validXlsx = false;
                if (okTk && tmpThongKe.exists() && tmpThongKe.length() > 0) {
                    try (FileInputStream fis = new FileInputStream(tmpThongKe);
                         XSSFWorkbook wb = new XSSFWorkbook(fis)) {
                        String title = wb.getSheetAt(0).getRow(0).getCell(0).getStringCellValue();
                        validXlsx = title.contains("THỐNG KÊ THU PHÍ");
                    }
                }
                assertTrue("E5-13: Xuất Excel thống kê .xlsx UTF-8 hợp lệ", validXlsx);
            }

            // T6: Chặn khoảng ngày ngược & kiểm tra Dashboard + NFR-005 < 2000ms
            assertThrows("E5-14: Chặn khoảng ngày denNgay < tuNgay ở getThongKe",
                    IllegalArgumentException.class,
                    () -> service.getThongKe(null, "ALL", null, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 10)));

            long start = System.nanoTime();
            DashboardSummary db = service.getDashboardSummary();
            List<NhanKhauTraCuuRow> nkList = service.searchNhanKhau("", "ALL", "ALL");
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
            assertTrue("E5-15: Dashboard & Tra cứu phản hồi < 2000ms (thực tế " + elapsedMs + " ms)",
                    db.getSoHoDangO() >= 11 && !nkList.isEmpty() && elapsedMs < 2000);

            boolean okTc = service.exportTraCuuNhanKhau(nkList, tmpTraCuu);
            assertTrue("E5-16: Xuất Excel tra cứu nhân khẩu & ghi Audit Log EXPORT",
                    okTc && tmpTraCuu.exists() && countNewExportLogs(maxAuditLogIdBefore) >= 2);
        } catch (Exception e) {
            total++;
            System.out.println("[FAIL] Lỗi ngoài dự kiến: " + e.getMessage());
            e.printStackTrace();
        } finally {
            SessionManager.clearSession();
            if (tmpThongKe.exists()) tmpThongKe.delete();
            if (tmpTraCuu.exists()) tmpTraCuu.delete();
            cleanupExportLogs(maxAuditLogIdBefore);
        }

        System.out.println("=== KẾT QUẢ E5 TEST: " + pass + "/" + total + " [PASS] ===");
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

    private static boolean eqMoney(BigDecimal actual, String expected) {
        return actual != null && actual.compareTo(new BigDecimal(expected)) == 0;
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

    private static int countNewExportLogs(int afterId) {
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT COUNT(*) FROM audit_log WHERE hanh_dong = 'EXPORT' AND id > ?")) {
            ps.setInt(1, afterId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            return 0;
        }
    }

    private static void cleanupExportLogs(int afterId) {
        try (Connection conn = MysqlConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "DELETE FROM audit_log WHERE hanh_dong = 'EXPORT' AND id > ?")) {
            ps.setInt(1, afterId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.out.println("[WARN] Dọn audit_log test gặp lỗi: " + e.getMessage());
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