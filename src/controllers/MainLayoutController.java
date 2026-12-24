package controllers;

import application.Main;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import models.KyThu;
import models.ThongKeDong;
import models.User;
import services.AuthService;
import services.ThongKeService;
import services.ThongKeService.BienLaiTraCuuRow;
import services.ThongKeService.DashboardSummary;
import services.ThongKeService.ThongKeTongHop;
import utils.SessionManager;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URL;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class MainLayoutController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AuthService authService = new AuthService();
    private final ThongKeService thongKeService = new ThongKeService();

    @FXML private Button btnNavDashboard;
    @FXML private Label lblGroupDanCu;
    @FXML private Button btnNavHoKhau;
    @FXML private Button btnNavNhanKhau;
    @FXML private Button btnNavBienDong;
    @FXML private Button btnNavKhoanThu;
    @FXML private Button btnNavKyThu;
    @FXML private Button btnNavThuPhi;
    @FXML private Button btnNavCongNo;
    @FXML private Button btnNavTraCuu;
    @FXML private Button btnNavThongKe;
    @FXML private Button btnNavAdmin;
    @FXML private Button btnNavProfile;

    @FXML private Label lblSidebarKyThu;
    @FXML private Label lblSidebarQuyMo;
    @FXML private Label lblPageTitle;
    @FXML private Label lblPageSubtitle;
    @FXML private Label lblUserAvatar;
    @FXML private Label lblUserBadge;
    @FXML private Button btnLogout;
    @FXML private StackPane contentArea;

    private List<Button> navButtons;

    @FXML
    public void initialize() {
        User currentUser = SessionManager.getCurrentUser();
        if (currentUser == null) {
            Main.showLoginView();
            return;
        }

        navButtons = Arrays.asList(
                btnNavDashboard, btnNavHoKhau, btnNavNhanKhau, btnNavBienDong,
                btnNavKhoanThu, btnNavKyThu, btnNavThuPhi, btnNavCongNo,
                btnNavTraCuu, btnNavThongKe, btnNavAdmin, btnNavProfile
        );

        refreshUserHeader();
        applyRolePermissions();
        wireNavigation();

        if (btnLogout != null) {
            btnLogout.setOnAction(e -> {
                authService.dangXuat();
                Main.showLoginView();
            });
        }

        openDashboard();
    }

    public void refreshUserHeader() {
        User currentUser = SessionManager.getCurrentUser();
        if (currentUser == null) {
            return;
        }
        String roleLabel = AuthController.formatRoleLabel(currentUser.getRole());
        if (lblUserBadge != null) {
            lblUserBadge.setText(roleLabel + " (" + currentUser.getUsername() + ")");
        }
        if (lblUserAvatar != null) {
            lblUserAvatar.setText(AuthController.buildAvatarInitials(currentUser));
        }
    }

    private void applyRolePermissions() {
        if (SessionManager.hasRole(AuthService.ROLE_TRUONG_BQT)) {
            return;
        }
        // THANH_VIEN_BQT và THU_QUY đều bị chặn Quản trị & Nhật ký (UC15)
        hideNode(btnNavAdmin);

        // THANH_VIEN_BQT bị chặn Thu phí & Biên lai (UC11)
        if (SessionManager.hasRole(AuthService.ROLE_THANH_VIEN_BQT)) {
            hideNode(btnNavThuPhi);
        }

        // THU_QUY bị chặn Cư dân & Căn hộ (UC04-UC07) và Khoản thu / Lập kỳ thu (UC08-UC10)
        if (SessionManager.hasRole(AuthService.ROLE_THU_QUY)) {
            hideNode(lblGroupDanCu);
            hideNode(btnNavHoKhau);
            hideNode(btnNavNhanKhau);
            hideNode(btnNavBienDong);
            hideNode(btnNavKhoanThu);
            hideNode(btnNavKyThu);
        }
    }

    private void wireNavigation() {
        Map<Button, String[]> modulePages = new LinkedHashMap<>();
        modulePages.put(btnNavThuPhi, new String[]{
                "Thu phí & Biên lai",
                "Ghi nhận khoản nộp, in biên lai và quản lý hủy giao dịch sai"
        });
        modulePages.put(btnNavCongNo, new String[]{
                "Theo dõi công nợ",
                "Danh sách các hộ chưa nộp hoặc nộp thiếu phí bắt buộc"
        });

        for (Map.Entry<Button, String[]> entry : modulePages.entrySet()) {
            Button btn = entry.getKey();
            String[] meta = entry.getValue();
            if (btn != null) {
                btn.setOnAction(e -> {
                    if (btn == btnNavThuPhi) {
                        openThuPhi(meta[0], meta[1]);
                        return;
                    }
                    if (btn == btnNavCongNo) {
                        openCongNo(meta[0], meta[1]);
                        return;
                    }
                    setActiveNav(btn);
                    setHeader(meta[0], meta[1]);
                    setContent(createModulePlaceholder(meta[0], meta[1]));
                });
            }
        }

        if (btnNavDashboard != null) {
            btnNavDashboard.setOnAction(e -> openDashboard());
        }
        if (btnNavProfile != null) {
            btnNavProfile.setOnAction(e -> openProfile());
        }
        if (btnNavHoKhau != null) {
            btnNavHoKhau.setOnAction(e -> openHoKhau());
        }
        if (btnNavNhanKhau != null) {
            btnNavNhanKhau.setOnAction(e -> openNhanKhau());
        }
        if (btnNavBienDong != null) {
            btnNavBienDong.setOnAction(e -> openBienDongBaoCao());
        }
        if (btnNavKhoanThu != null) {
            btnNavKhoanThu.setOnAction(e -> openBillingView(btnNavKhoanThu, "Danh mục Khoản thu",
                    "Thiết lập khoản thu bắt buộc và đợt đóng góp tự nguyện", "KhoanThuView.fxml"));
        }
        if (btnNavKyThu != null) {
            btnNavKyThu.setOnAction(e -> openBillingView(btnNavKyThu, "Lập kỳ thu hàng tháng",
                    "Lập kỳ, xem phiếu thu và xuất thông báo thu", "KyThuView.fxml"));
        }
        if (btnNavTraCuu != null) {
            btnNavTraCuu.setOnAction(e -> openTraCuu());
        }
        if (btnNavThongKe != null) {
            btnNavThongKe.setOnAction(e -> openThongKe());
        }
        if (btnNavAdmin != null) {
            btnNavAdmin.setOnAction(e -> openAdmin());
        }
    }

    private void openBillingView(Button button, String title, String subtitle, String fileName) {
        if (!SessionManager.hasRole(AuthService.ROLE_TRUONG_BQT)
                && !SessionManager.hasRole(AuthService.ROLE_THANH_VIEN_BQT)) {
            return;
        }
        try {
            Parent view = createLoader("/views/khoanthu/" + fileName).load();
            setActiveNav(button);
            setHeader(title, subtitle);
            setContent(view);
        } catch (IOException e) {
            throw new IllegalStateException("Lỗi nạp " + fileName, e);
        }
    }

    private void openDashboard() {
        setActiveNav(btnNavDashboard);
        FXMLLoader loader = createLoader("/views/thongke/DashboardView.fxml");
        try {
            Parent root = loader.load();
            DashboardSummary summary = thongKeService.getDashboardSummary();
            String kyText = summary.getKyMoiNhat() != null
                    ? String.format("Kỳ %02d/%d", summary.getKyMoiNhat().getThang(), summary.getKyMoiNhat().getNam())
                    : "Chưa có kỳ thu";
            setHeader(
                    "Trang chủ tổng quan — Chung cư BlueMoon",
                    "Tổng hợp tình hình dân cư, tiến độ thu phí " + kyText + " và các đầu việc cần xử lý"
            );
            wireDashboardData(loader.getNamespace(), summary);
            setContent(root);
        } catch (IOException e) {
            throw new RuntimeException("Lỗi nạp DashboardView.fxml: " + e.getMessage(), e);
        }
    }

    private void openProfile() {
        setActiveNav(btnNavProfile);
        setHeader(
                "Tài khoản cá nhân & Đổi mật khẩu",
                "Quản lý thông tin hồ sơ cá nhân và bảo mật tài khoản đang đăng nhập"
        );
        FXMLLoader loader = createLoader("/views/auth/ProfileView.fxml");
        try {
            Parent root = loader.load();
            AuthController profileController = loader.getController();
            if (profileController != null) {
                profileController.setOnProfileUpdated(this::refreshUserHeader);
            }
            setContent(root);
        } catch (IOException e) {
            throw new RuntimeException("Lỗi nạp ProfileView.fxml: " + e.getMessage(), e);
        }
    }

    private boolean canAccessE2() {
        return SessionManager.hasRole(AuthService.ROLE_TRUONG_BQT)
                || SessionManager.hasRole(AuthService.ROLE_THANH_VIEN_BQT);
    }

    private void openHoKhau() {
        if (!canAccessE2()) {
            return;
        }
        setActiveNav(btnNavHoKhau);
        setHeader(
                "Quản lý Hộ gia đình / Căn hộ",
                "Danh mục căn hộ, diện tích tính phí và thông tin chủ hộ"
        );
        FXMLLoader loader = createLoader("/views/hokhau/HoKhauView.fxml");
        try {
            Parent root = loader.load();
            setContent(root);
        } catch (IOException e) {
            throw new RuntimeException("Lỗi nạp HoKhauView.fxml: " + e.getMessage(), e);
        }
    }

    private void openNhanKhau() {
        if (!canAccessE2()) {
            return;
        }
        setActiveNav(btnNavNhanKhau);
        setHeader(
                "Quản lý Nhân khẩu",
                "Danh sách thành viên trong hộ gia đình và cập nhật chủ hộ"
        );
        FXMLLoader loader = createLoader("/views/nhankhau/NhanKhauView.fxml");
        try {
            Parent root = loader.load();
            setContent(root);
        } catch (IOException e) {
            throw new RuntimeException("Lỗi nạp NhanKhauView.fxml: " + e.getMessage(), e);
        }
    }

    private void openThuPhi(String title, String subtitle) {
        if (SessionManager.hasRole(AuthService.ROLE_THU_QUY)
                || SessionManager.hasRole(AuthService.ROLE_TRUONG_BQT)) {
            openE4View(btnNavThuPhi, title, subtitle, "ThuPhiView.fxml");
        }
    }

    private void openCongNo(String title, String subtitle) {
        if (SessionManager.hasRole(AuthService.ROLE_THANH_VIEN_BQT)
                || SessionManager.hasRole(AuthService.ROLE_THU_QUY)
                || SessionManager.hasRole(AuthService.ROLE_TRUONG_BQT)) {
            openE4View(btnNavCongNo, title, subtitle, "CongNoView.fxml");
        }
    }

    private void openE4View(Button button, String title, String subtitle, String fileName) {
        try {
            Parent root = createLoader("/views/thuphi/" + fileName).load();
            setActiveNav(button);
            setHeader(title, subtitle);
            setContent(root);
        } catch (IOException e) {
            throw new IllegalStateException("Lỗi nạp " + fileName, e);
        }
    }

    private void openBienDongBaoCao() {
        if (!canAccessE2()) {
            return;
        }
        setActiveNav(btnNavBienDong);
        setHeader(
                "Biến động Nhân khẩu & Báo cáo",
                "Ghi nhận tạm trú, tạm vắng, chuyển đến, chuyển đi, sinh mới, qua đời và xuất báo cáo Excel"
        );
        FXMLLoader loader = createLoader("/views/nhankhau/BaoCaoNhanKhauView.fxml");
        try {
            Parent root = loader.load();
            setContent(root);
        } catch (IOException e) {
            throw new RuntimeException("Lỗi nạp BaoCaoNhanKhauView.fxml: " + e.getMessage(), e);
        }
    }

    private void openTraCuu() {
        setActiveNav(btnNavTraCuu);
        setHeader(
                "Tra cứu đa tiêu chí",
                "Tìm kiếm nhanh hộ gia đình, nhân khẩu và biên lai thu phí (NFR-005 ≤ 2s)"
        );
        FXMLLoader loader = createLoader("/views/thongke/TraCuuView.fxml");
        try {
            Parent root = loader.load();
            setContent(root);
        } catch (IOException e) {
            throw new RuntimeException("Lỗi nạp TraCuuView.fxml: " + e.getMessage(), e);
        }
    }

    private void openThongKe() {
        setActiveNav(btnNavThongKe);
        setHeader(
                "Thống kê tình hình thu phí",
                "Tổng hợp doanh thu hợp lệ, tỷ lệ hoàn thành theo từng khoản thu và xuất Excel"
        );
        FXMLLoader loader = createLoader("/views/thongke/ThongKeView.fxml");
        try {
            Parent root = loader.load();
            setContent(root);
        } catch (IOException e) {
            throw new RuntimeException("Lỗi nạp ThongKeView.fxml: " + e.getMessage(), e);
        }
    }

    private void openAdmin() {
        if (!SessionManager.hasRole(AuthService.ROLE_TRUONG_BQT)) {
            return;
        }
        setActiveNav(btnNavAdmin);
        setHeader(
                "Quản trị tài khoản & Nhật ký hệ thống",
                "Phê duyệt tài khoản mới, phân quyền vai trò và theo dõi nhật ký thao tác (chỉ Trưởng BQT)"
        );
        try {
            FXMLLoader accountLoader = createLoader("/views/admin/AdminAccountView.fxml");
            Parent accountView = accountLoader.load();

            FXMLLoader auditLoader = createLoader("/views/admin/AuditLogView.fxml");
            Parent auditView = auditLoader.load();
            AdminController auditController = auditLoader.getController();

            Tab tabAccounts = new Tab("Quản trị Tài khoản (UC15a)", accountView);
            Tab tabAudit = new Tab("Nhật ký hệ thống — Audit Log (UC15b)", auditView);

            TabPane tabPane = new TabPane(tabAccounts, tabAudit);
            tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
            tabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
                if (newTab == tabAudit && auditController != null) {
                    auditController.refreshAuditLogs();
                }
            });

            VBox wrapper = new VBox(tabPane);
            wrapper.setStyle("-fx-padding: 12 18 18 18;");
            VBox.setVgrow(tabPane, Priority.ALWAYS);

            setContent(wrapper);
        } catch (IOException e) {
            throw new RuntimeException("Lỗi nạp giao diện Quản trị & Nhật ký: " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private void wireDashboardData(Map<String, Object> ns, DashboardSummary summary) {
        KyThu ky = summary.getKyMoiNhat();
        ThongKeTongHop tk = summary.getThongKeKyMoiNhat();

        // Cập nhật sidebar meta
        if (lblSidebarKyThu != null) {
            lblSidebarKyThu.setText(ky != null ? String.format("%02d/%d", ky.getThang(), ky.getNam()) : "--/----");
        }
        if (lblSidebarQuyMo != null) {
            lblSidebarQuyMo.setText(summary.getSoHoDangO() + " hộ • " + summary.getTongNhanKhauCuTru() + " NK");
        }

        // 4 thẻ KPI
        setLabelText(ns, "lblTongHo", summary.getSoHoDangO() + " hộ");
        String ngungSub = summary.getSoHoNgungSuDung() > 0
                ? ("+" + summary.getSoHoNgungSuDung() + " hộ cũ ngừng sử dụng ("
                   + String.join(", ", summary.getDsCanHoNgungSuDung()) + ")")
                : "Không có hộ ngừng sử dụng";
        setLabelText(ns, "lblTongHoSub", ngungSub);

        setLabelText(ns, "lblTongNhanKhau", summary.getTongNhanKhauCuTru() + " người");
        setLabelText(ns, "lblTongNhanKhauSub",
                summary.getSoThuongTru() + " Thường trú • "
                + summary.getSoTamTru() + " Tạm trú • "
                + summary.getSoTamVang() + " Tạm vắng");

        setLabelText(ns, "lblDaThuKy", ThongKeService.formatMoney(tk.getTongDaThuBatBuoc()) + " VNĐ");
        setLabelText(ns, "lblDaThuKySub",
                "Đạt " + ThongKeService.formatPercent(tk.getTyLeBatBuoc()) + " tổng phải thu bắt buộc");

        List<String> chuaHt = summary.getDsCanHoChuaHoanThanh();
        setLabelText(ns, "lblHoChuaHoanThanh", chuaHt.size() + " hộ");
        String hanText = (ky != null && ky.getHanNop() != null)
                ? (" (Hạn " + ky.getHanNop().format(DateTimeFormatter.ofPattern("dd/MM")) + ")")
                : "";
        setLabelText(ns, "lblHoChuaHoanThanhSub",
                "Còn thiếu: " + ThongKeService.formatMoney(tk.getTongConThieuBatBuoc()) + " VNĐ" + hanText);

        // Tiến độ các khoản thu chính
        if (ky != null) {
            setLabelText(ns, "lblProgressHeader",
                    String.format("Tình hình thu phí Kỳ Tháng %02d/%d", ky.getThang(), ky.getNam()));
        }

        List<ThongKeDong> bbRows = tk.getDanhSachDong().stream()
                .filter(d -> !d.isTuNguyen())
                .collect(Collectors.toList());
        if (bbRows.size() >= 1) {
            bindMandatoryProgress(ns, "lblPhiDichVu", "pbPhiDichVu", bbRows.get(0));
        }
        if (bbRows.size() >= 2) {
            bindMandatoryProgress(ns, "lblPhiQuanLy", "pbPhiQuanLy", bbRows.get(1));
        }

        BigDecimal tongTN = tk.getTongDaThuTuNguyen();
        int soHoTN = tk.getSoHoThamGiaTuNguyen();
        setLabelText(ns, "lblQuyTuNguyen",
                ThongKeService.formatMoney(tongTN) + " VNĐ (" + soHoTN + " hộ tham gia)");
        ProgressBar pbTN = (ProgressBar) ns.get("pbQuyTuNguyen");
        if (pbTN != null) {
            double ratioTN = summary.getSoHoDangO() > 0
                    ? Math.min(1.0, (double) soHoTN / summary.getSoHoDangO()) : 0.0;
            pbTN.setProgress(ratioTN);
        }

        // Cảnh báo Action Center
        Label lblAlertChoDuyet = (Label) ns.get("lblAlertChoDuyet");
        if (lblAlertChoDuyet != null) {
            List<String> pending = summary.getDsTaiKhoanChoDuyet();
            if (pending.isEmpty()) {
                lblAlertChoDuyet.setText("Không có tài khoản đang chờ phê duyệt");
            } else {
                lblAlertChoDuyet.setText(pending.size() + " tài khoản đang chờ phê duyệt — "
                        + String.join(", ", pending));
            }
        }

        Label lblAlertChuaDong = (Label) ns.get("lblAlertChuaDong");
        if (lblAlertChuaDong != null) {
            String kyLabel = ky != null ? String.format("kỳ %02d/%d", ky.getThang(), ky.getNam()) : "kỳ hiện hành";
            if (chuaHt.isEmpty()) {
                lblAlertChuaDong.setText("Tất cả hộ đã hoàn thành nghĩa vụ phí " + kyLabel);
            } else {
                lblAlertChuaDong.setText(chuaHt.size() + " hộ chưa hoàn thành phí " + kyLabel
                        + " — " + String.join(", ", chuaHt));
            }
        }

        // Bảng 5 giao dịch gần đây từ DB thật
        TableView<TransactionRow> table = (TableView<TransactionRow>) ns.get("tblGiaoDichGanDay");
        if (table != null) {
            List<TableColumn<TransactionRow, ?>> cols = table.getColumns();
            if (cols.size() >= 8) {
                ((TableColumn<TransactionRow, String>) cols.get(0)).setCellValueFactory(c -> c.getValue().maBienLai);
                ((TableColumn<TransactionRow, String>) cols.get(1)).setCellValueFactory(c -> c.getValue().canHo);
                ((TableColumn<TransactionRow, String>) cols.get(2)).setCellValueFactory(c -> c.getValue().nguoiNop);
                ((TableColumn<TransactionRow, String>) cols.get(3)).setCellValueFactory(c -> c.getValue().khoanThu);

                TableColumn<TransactionRow, String> colHinhThuc = (TableColumn<TransactionRow, String>) cols.get(4);
                colHinhThuc.setCellValueFactory(c -> c.getValue().hinhThuc);
                colHinhThuc.setCellFactory(col -> createBadgeCell(val ->
                        "Chuyển khoản".equals(val) ? "badge-info" : "badge-neutral"));

                ((TableColumn<TransactionRow, String>) cols.get(5)).setCellValueFactory(c -> c.getValue().ngayNop);
                ((TableColumn<TransactionRow, String>) cols.get(6)).setCellValueFactory(c -> c.getValue().soTien);

                TableColumn<TransactionRow, String> colTrangThai = (TableColumn<TransactionRow, String>) cols.get(7);
                colTrangThai.setCellValueFactory(c -> c.getValue().trangThai);
                colTrangThai.setCellFactory(col -> createBadgeCell(val ->
                        val.contains("Hợp lệ") ? "badge-success" : "badge-danger"));
            }

            ObservableList<TransactionRow> liveRows = FXCollections.observableArrayList();
            for (BienLaiTraCuuRow r : summary.getGiaoDichGanDay()) {
                liveRows.add(new TransactionRow(
                        r.getMaBienLai(),
                        r.getMaCanHo(),
                        r.getNguoiNop(),
                        r.getTenKhoanThu(),
                        ThongKeService.formatHinhThuc(r.getHinhThuc()),
                        r.getNgayNop() != null ? r.getNgayNop().format(DATE_FMT) : "",
                        ThongKeService.formatMoney(r.getSoTienNop()),
                        "HOP_LE".equalsIgnoreCase(r.getTrangThai()) ? "• Hợp lệ" : "• Đã hủy"
                ));
            }
            table.setItems(liveRows);
        }

        // Phân quyền & gắn sự kiện 5 nút thao tác nhanh
        Button btnQuickThuPhi = (Button) ns.get("btnQuickThuPhi");
        Button btnQuickDuyet = (Button) ns.get("btnQuickDuyetTaiKhoan");
        Button btnQuickCongNo = (Button) ns.get("btnQuickCongNo");
        Button btnQuickTraCuu = (Button) ns.get("btnQuickTraCuu");
        Button btnQuickExport = (Button) ns.get("btnQuickExport");

        if (!SessionManager.hasRole(AuthService.ROLE_TRUONG_BQT)) {
            hideNode(btnQuickDuyet);
            hideNode(lblAlertChoDuyet);
        }

        Label lblAlertCount = (Label) ns.get("lblAlertCount");
        if (lblAlertCount != null) {
            int alertCount = 0;
            if (SessionManager.hasRole(AuthService.ROLE_TRUONG_BQT)
                    && !summary.getDsTaiKhoanChoDuyet().isEmpty()) {
                alertCount++;
            }
            if (!chuaHt.isEmpty()) {
                alertCount++;
            }
            lblAlertCount.setText(alertCount + " cảnh báo");
            lblAlertCount.getStyleClass().setAll(alertCount == 0 ? "badge-success" : "badge-danger");
        }
        
        if (SessionManager.hasRole(AuthService.ROLE_THANH_VIEN_BQT)) {
            hideNode(btnQuickThuPhi);
        }

        if (btnQuickThuPhi != null && btnNavThuPhi != null && btnNavThuPhi.isVisible()) {
            btnQuickThuPhi.setOnAction(e -> btnNavThuPhi.fire());
        }
        if (btnQuickDuyet != null && btnNavAdmin != null && btnNavAdmin.isVisible()) {
            btnQuickDuyet.setOnAction(e -> btnNavAdmin.fire());
        }
        if (btnQuickCongNo != null && btnNavCongNo != null) {
            btnQuickCongNo.setOnAction(e -> btnNavCongNo.fire());
        }
        if (btnQuickTraCuu != null && btnNavTraCuu != null) {
            btnQuickTraCuu.setOnAction(e -> btnNavTraCuu.fire());
        }
        if (btnQuickExport != null) {
            btnQuickExport.setOnAction(e -> exportDashboardQuickExcel(summary, btnQuickExport));
        }
    }

    private void bindMandatoryProgress(Map<String, Object> ns, String labelId, String barId, ThongKeDong row) {
        setLabelText(ns, labelId,
                ThongKeService.formatMoney(row.getTongDaThu()) + " / "
                + ThongKeService.formatMoney(row.getTongPhaiThu()) + " VNĐ ("
                + ThongKeService.formatPercent(row.getTyLeHoanThanh()) + ")");
        ProgressBar pb = (ProgressBar) ns.get(barId);
        if (pb != null) {
            pb.setProgress(Math.max(0.0, Math.min(1.0, row.getTyLeHoanThanh() / 100.0)));
        }
    }

    private void exportDashboardQuickExcel(DashboardSummary summary, Button anchor) {
        ThongKeTongHop tk = summary.getThongKeKyMoiNhat();
        if (tk == null || tk.getDanhSachDong().isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Không có dữ liệu", "Chưa có dữ liệu kỳ thu để xuất Excel.");
            return;
        }
        KyThu ky = summary.getKyMoiNhat();
        String kyLabel = ky != null ? String.format("Kỳ %02d/%d", ky.getThang(), ky.getNam()) : "Tất cả kỳ";
        String kyFile = ky != null ? String.format("%02d_%d", ky.getThang(), ky.getNam()) : "TatCaKy";

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Xuất báo cáo tổng hợp thu phí (.xlsx)");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel Workbook (*.xlsx)", "*.xlsx"));
        chooser.setInitialFileName("ThongKe_BlueMoon_" + kyFile + "_" + LocalDate.now() + ".xlsx");

        Stage owner = (anchor != null && anchor.getScene() != null)
                ? (Stage) anchor.getScene().getWindow() : null;
        File out = chooser.showSaveDialog(owner);
        if (out == null) return;
        if (!out.getName().toLowerCase().endsWith(".xlsx")) {
            out = new File(out.getParentFile(), out.getName() + ".xlsx");
        }

        try {
            boolean ok = thongKeService.exportThongKe(tk, kyLabel, null, null, out);
            if (ok) {
                showAlert(Alert.AlertType.INFORMATION, "Xuất Excel thành công",
                        "Đã xuất báo cáo thống kê tới:\n" + out.getAbsolutePath());
            } else {
                showAlert(Alert.AlertType.ERROR, "Xuất Excel thất bại",
                        "Không thể ghi tệp Excel. Kiểm tra tệp có đang mở không.");
            }
        } catch (Exception ex) {
            showAlert(Alert.AlertType.ERROR, "Lỗi xuất Excel", ex.getMessage());
        }
    }

    private void setLabelText(Map<String, Object> ns, String fxId, String text) {
        Label lbl = (Label) ns.get(fxId);
        if (lbl != null) {
            lbl.setText(text);
        }
    }

    private FXMLLoader createLoader(String resourcePath) {
        URL url = getClass().getResource(resourcePath);
        if (url == null) {
            throw new IllegalStateException("Không tìm thấy tệp FXML: " + resourcePath);
        }
        return new FXMLLoader(url);
    }

    private void setHeader(String title, String subtitle) {
        if (lblPageTitle != null) lblPageTitle.setText(title);
        if (lblPageSubtitle != null) lblPageSubtitle.setText(subtitle);
    }

    private void setContent(Node node) {
        if (contentArea != null) {
            contentArea.getChildren().setAll(node);
        }
    }

    private void setActiveNav(Button active) {
        for (Button btn : navButtons) {
            if (btn == null) continue;
            btn.getStyleClass().removeAll("nav-btn", "nav-btn-active");
            btn.getStyleClass().add(btn == active ? "nav-btn-active" : "nav-btn");
        }
    }

    private void hideNode(Node node) {
        if (node != null) {
            node.setVisible(false);
            node.setManaged(false);
        }
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    private VBox createModulePlaceholder(String title, String subtitle) {
        VBox page = new VBox(16);
        page.getStyleClass().add("page-container");

        VBox card = new VBox(10);
        card.getStyleClass().add("card");
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(28));

        Label lblTitle = new Label(title);
        lblTitle.getStyleClass().add("h1");

        Label lblSub = new Label(subtitle);
        lblSub.getStyleClass().add("caption");
        lblSub.setWrapText(true);

        Label lblInfo = new Label("Chức năng này đang được hoàn thiện ở các giai đoạn tiếp theo.");
        lblInfo.getStyleClass().add("alert-info");
        lblInfo.setMaxWidth(Double.MAX_VALUE);
        lblInfo.setWrapText(true);

        card.getChildren().addAll(lblTitle, lblSub, lblInfo);
        page.getChildren().add(card);
        return page;
    }

    private TableCell<TransactionRow, String> createBadgeCell(Function<String, String> styleResolver) {
        return new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    Label badge = new Label(item);
                    badge.getStyleClass().add(styleResolver.apply(item));
                    setGraphic(badge);
                    setText(null);
                    setAlignment(Pos.CENTER);
                }
            }
        };
    }

    public static class TransactionRow {
        final SimpleStringProperty maBienLai;
        final SimpleStringProperty canHo;
        final SimpleStringProperty nguoiNop;
        final SimpleStringProperty khoanThu;
        final SimpleStringProperty hinhThuc;
        final SimpleStringProperty ngayNop;
        final SimpleStringProperty soTien;
        final SimpleStringProperty trangThai;

        public TransactionRow(String maBienLai, String canHo, String nguoiNop, String khoanThu,
                              String hinhThuc, String ngayNop, String soTien, String trangThai) {
            this.maBienLai = new SimpleStringProperty(maBienLai);
            this.canHo = new SimpleStringProperty(canHo);
            this.nguoiNop = new SimpleStringProperty(nguoiNop);
            this.khoanThu = new SimpleStringProperty(khoanThu);
            this.hinhThuc = new SimpleStringProperty(hinhThuc);
            this.ngayNop = new SimpleStringProperty(ngayNop);
            this.soTien = new SimpleStringProperty(soTien);
            this.trangThai = new SimpleStringProperty(trangThai);
        }
    }
}