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
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import models.User;
import services.AuthService;
import utils.SessionManager;

import java.io.IOException;
import java.net.URL;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class MainLayoutController {

    private final AuthService authService = new AuthService();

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
        modulePages.put(btnNavBienDong, new String[]{
                "Biến động Nhân khẩu & Báo cáo",
                "Ghi nhận tạm trú, tạm vắng, chuyển đến, chuyển đi và xuất báo cáo Excel"
        });
        modulePages.put(btnNavThuPhi, new String[]{
                "Thu phí & Biên lai",
                "Ghi nhận khoản nộp, in biên lai và quản lý hủy giao dịch sai"
        });
        modulePages.put(btnNavCongNo, new String[]{
                "Theo dõi công nợ",
                "Danh sách các hộ chưa nộp hoặc nộp thiếu phí bắt buộc"
        });
        modulePages.put(btnNavTraCuu, new String[]{
                "Tra cứu đa tiêu chí",
                "Tìm kiếm nhanh hộ gia đình, nhân khẩu và biên lai thu phí"
        });
        modulePages.put(btnNavThongKe, new String[]{
                "Thống kê tình hình thu phí",
                "Tổng hợp doanh thu, tỷ lệ hoàn thành theo từng khoản thu và xuất Excel"
        });
        modulePages.put(btnNavAdmin, new String[]{
                "Quản trị tài khoản & Nhật ký hệ thống",
                "Phê duyệt tài khoản mới, phân quyền vai trò và theo dõi nhật ký thao tác"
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
        if (btnNavKhoanThu != null) {
            btnNavKhoanThu.setOnAction(e -> openBillingView(btnNavKhoanThu, "Danh mục Khoản thu",
                    "Thiết lập khoản thu bắt buộc và đợt đóng góp tự nguyện", "KhoanThuView.fxml"));
        }
        if (btnNavKyThu != null) {
            btnNavKyThu.setOnAction(e -> openBillingView(btnNavKyThu, "Lập kỳ thu hàng tháng",
                    "Lập kỳ, xem phiếu thu và xuất thông báo thu", "KyThuView.fxml"));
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
        setHeader(
                "Trang chủ tổng quan — Chung cư BlueMoon",
                "Tổng hợp tình hình dân cư, tiến độ thu phí Kỳ 11/2026 và các đầu việc cần xử lý"
        );
        FXMLLoader loader = createLoader("/views/thongke/DashboardView.fxml");
        try {
            Parent root = loader.load();
            wireDashboardTemporaryPreview(loader.getNamespace());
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

    @SuppressWarnings("unchecked")
    private void wireDashboardTemporaryPreview(Map<String, Object> ns) {
        // Giữ dữ liệu hiển thị tạm cho đến khi GĐ 2 gắn ThongKeController & ThongKeService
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
                colTrangThai.setCellFactory(col -> createBadgeCell(val -> "badge-success"));
            }

            ObservableList<TransactionRow> sampleRows = FXCollections.observableArrayList(
                    new TransactionRow("BL-202611-0020", "P1408", "Vũ Thị Lan Hương", "Quỹ Vì người nghèo 2026", "Chuyển khoản", "20/11/2026", "300.000", "• Hợp lệ"),
                    new TransactionRow("BL-202611-0017", "P2006", "Đỗ Thị Mai", "Phí dịch vụ chung cư", "Tiền mặt", "19/11/2026", "150.000", "• Hợp lệ"),
                    new TransactionRow("BL-202611-0016", "P1804", "Bùi Đức Long", "Phí quản lý chung cư", "Chuyển khoản", "18/11/2026", "200.000", "• Hợp lệ"),
                    new TransactionRow("BL-202611-0015", "P1804", "Bùi Đức Long", "Phí dịch vụ chung cư", "Chuyển khoản", "18/11/2026", "400.000", "• Hợp lệ"),
                    new TransactionRow("BL-202611-0019", "P0805", "Lê Minh Cường", "Quỹ Vì người nghèo 2026", "Chuyển khoản", "18/11/2026", "500.000", "• Hợp lệ")
            );
            table.setItems(sampleRows);
        }

        Button btnQuickThuPhi = (Button) ns.get("btnQuickThuPhi");
        Button btnQuickDuyet = (Button) ns.get("btnQuickDuyetTaiKhoan");
        Button btnQuickCongNo = (Button) ns.get("btnQuickCongNo");
        Button btnQuickTraCuu = (Button) ns.get("btnQuickTraCuu");
        Label lblAlertChoDuyet = (Label) ns.get("lblAlertChoDuyet");

        if (!SessionManager.hasRole(AuthService.ROLE_TRUONG_BQT)) {
            hideNode(btnQuickDuyet);
            hideNode(lblAlertChoDuyet);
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
        if (btnQuickCongNo != null && btnNavCongNo != null) btnQuickCongNo.setOnAction(e -> btnNavCongNo.fire());
        if (btnQuickTraCuu != null && btnNavTraCuu != null) btnQuickTraCuu.setOnAction(e -> btnNavTraCuu.fire());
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
