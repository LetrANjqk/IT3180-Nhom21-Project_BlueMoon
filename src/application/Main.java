package application;

import javafx.application.Application;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Main extends Application {
    private static final double AUTH_WIDTH = 1120;
    private static final double AUTH_HEIGHT = 645;
    private static final double MAIN_MIN_WIDTH = 1280;
    private static final double MAIN_MIN_HEIGHT = 720;

    private Stage primaryStage;

    @Override
    public void start(Stage primaryStage) {
        this.primaryStage = primaryStage;
        primaryStage.setTitle("BlueMoon — Hệ thống Quản lý & Thu phí Chung cư");
        showLoginView();
        primaryStage.show();
    }

    private void showLoginView() {
        LoadedView view = loadFxml("/views/auth/LoginView.fxml");
        TextField txtUsername = view.get("txtUsername");
        PasswordField txtPassword = view.get("txtPassword");
        Label lblNotice = view.get("lblNotice");
        Button btnLogin = view.get("btnLogin");
        Hyperlink lnkRegister = view.get("lnkRegister");

        if (btnLogin != null) {
            btnLogin.setOnAction(e -> {
                String user = txtUsername != null ? txtUsername.getText().trim() : "";
                String pass = txtPassword != null ? txtPassword.getText() : "";
                if (user.isEmpty() || pass.isEmpty()) {
                    showInlineMessage(lblNotice, "Vui lòng nhập đầy đủ Tên đăng nhập và Mật khẩu.", "alert-danger");
                    return;
                }
                showMainLayout(user);
            });
        }
        if (lnkRegister != null) {
            lnkRegister.setOnAction(e -> showRegisterView());
        }
        setAuthScene(view.root);
    }

    private void showRegisterView() {
        LoadedView view = loadFxml("/views/auth/RegisterView.fxml");
        TextField txtHoTen = view.get("txtHoTen");
        TextField txtUsername = view.get("txtUsername");
        PasswordField txtPassword = view.get("txtPassword");
        PasswordField txtConfirm = view.get("txtConfirmPassword");
        Label lblMessage = view.get("lblMessage");
        Button btnRegister = view.get("btnRegister");
        Button btnBack = view.get("btnBackToLogin");

        if (btnRegister != null) {
            btnRegister.setOnAction(e -> {
                String hoTen = txtHoTen != null ? txtHoTen.getText().trim() : "";
                String username = txtUsername != null ? txtUsername.getText().trim() : "";
                String pass = txtPassword != null ? txtPassword.getText() : "";
                String confirm = txtConfirm != null ? txtConfirm.getText() : "";
                if (hoTen.isEmpty() || username.isEmpty() || pass.length() < 8) {
                    showInlineMessage(lblMessage,
                        "Vui lòng nhập Họ tên, Tên đăng nhập và Mật khẩu tối thiểu 8 ký tự.", "alert-danger");
                    return;
                }
                if (!pass.equals(confirm)) {
                    showInlineMessage(lblMessage, "Mật khẩu xác nhận không trùng khớp.", "alert-danger");
                    return;
                }
                showInlineMessage(lblMessage,
                    "Đăng ký thành công! Tài khoản \"" + username + "\" đang chờ Trưởng Ban Quản Trị phê duyệt.",
                    "alert-success");
            });
        }
        if (btnBack != null) {
            btnBack.setOnAction(e -> showLoginView());
        }
        setAuthScene(view.root);
    }

    private void showMainLayout(String loggedUsername) {
        LoadedView shell = loadFxml("/views/auth/MainLayout.fxml");
        StackPane contentArea = shell.get("contentArea");
        Label lblPageTitle = shell.get("lblPageTitle");
        Label lblPageSubtitle = shell.get("lblPageSubtitle");
        Label lblUserBadge = shell.get("lblUserBadge");
        Label lblUserAvatar = shell.get("lblUserAvatar");
        Button btnLogout = shell.get("btnLogout");

        String roleTitle = resolveRoleTitle(loggedUsername);
        if (lblUserBadge != null) {
            lblUserBadge.setText(roleTitle + " (" + loggedUsername + ")");
        }
        if (lblUserAvatar != null && loggedUsername != null && loggedUsername.length() >= 2) {
            lblUserAvatar.setText(loggedUsername.substring(0, 2).toUpperCase());
        }

        Button btnNavDashboard = shell.get("btnNavDashboard");
        Button btnNavHoKhau = shell.get("btnNavHoKhau");
        Button btnNavNhanKhau = shell.get("btnNavNhanKhau");
        Button btnNavBienDong = shell.get("btnNavBienDong");
        Button btnNavKhoanThu = shell.get("btnNavKhoanThu");
        Button btnNavKyThu = shell.get("btnNavKyThu");
        Button btnNavThuPhi = shell.get("btnNavThuPhi");
        Button btnNavCongNo = shell.get("btnNavCongNo");
        Button btnNavTraCuu = shell.get("btnNavTraCuu");
        Button btnNavThongKe = shell.get("btnNavThongKe");
        Button btnNavAdmin = shell.get("btnNavAdmin");
        Button btnNavProfile = shell.get("btnNavProfile");

        List<Button> navButtons = List.of(
            btnNavDashboard, btnNavHoKhau, btnNavNhanKhau, btnNavBienDong,
            btnNavKhoanThu, btnNavKyThu, btnNavThuPhi, btnNavCongNo,
            btnNavTraCuu, btnNavThongKe, btnNavAdmin, btnNavProfile
        );

        Map<Button, String[]> modulePages = new LinkedHashMap<>();
        modulePages.put(btnNavHoKhau, new String[]{
            "Quản lý Hộ gia đình / Căn hộ",
            "Danh mục căn hộ, diện tích tính phí và thông tin chủ hộ"
        });
        modulePages.put(btnNavNhanKhau, new String[]{
            "Quản lý Nhân khẩu",
            "Danh sách thành viên trong hộ gia đình và cập nhật chủ hộ"
        });
        modulePages.put(btnNavBienDong, new String[]{
            "Biến động Nhân khẩu & Báo cáo",
            "Ghi nhận tạm trú, tạm vắng, chuyển đến, chuyển đi và xuất báo cáo Excel"
        });
        modulePages.put(btnNavKhoanThu, new String[]{
            "Danh mục Khoản thu",
            "Thiết lập khoản thu bắt buộc theo diện tích và các đợt đóng góp tự nguyện"
        });
        modulePages.put(btnNavKyThu, new String[]{
            "Lập kỳ thu hàng tháng",
            "Khởi tạo danh sách phí hàng tháng và xuất thông báo thu tiền từng căn hộ"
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

        Runnable openProfile = () -> {
            setActiveNav(navButtons, btnNavProfile);
            setHeader(lblPageTitle, lblPageSubtitle,
                "Tài khoản cá nhân & Đổi mật khẩu",
                "Quản lý thông tin hồ sơ cá nhân và bảo mật tài khoản đang đăng nhập");
            LoadedView profileView = loadFxml("/views/auth/ProfileView.fxml");
            wireProfileView(profileView, loggedUsername, roleTitle);
            if (contentArea != null) {
                contentArea.getChildren().setAll(profileView.root);
            }
        };

        Runnable openDashboard = () -> {
            setActiveNav(navButtons, btnNavDashboard);
            setHeader(lblPageTitle, lblPageSubtitle,
                "Trang chủ tổng quan — Chung cư BlueMoon",
                "Tổng hợp tình hình dân cư, tiến độ thu phí Kỳ 11/2026 và các đầu việc cần xử lý");
            LoadedView dashboardView = loadFxml("/views/auth/DashboardView.fxml");
            wireDashboardView(dashboardView, btnNavThuPhi, btnNavAdmin, btnNavCongNo, btnNavTraCuu);
            if (contentArea != null) {
                contentArea.getChildren().setAll(dashboardView.root);
            }
        };

        for (Map.Entry<Button, String[]> entry : modulePages.entrySet()) {
            Button btn = entry.getKey();
            String[] meta = entry.getValue();
            if (btn != null) {
                btn.setOnAction(e -> {
                    setActiveNav(navButtons, btn);
                    setHeader(lblPageTitle, lblPageSubtitle, meta[0], meta[1]);
                    if (contentArea != null) {
                        contentArea.getChildren().setAll(createModulePlaceholder(meta[0], meta[1]));
                    }
                });
            }
        }

        if (btnNavDashboard != null) btnNavDashboard.setOnAction(e -> openDashboard.run());
        if (btnNavProfile != null) btnNavProfile.setOnAction(e -> openProfile.run());
        if (btnLogout != null) btnLogout.setOnAction(e -> showLoginView());

        openDashboard.run();

        Scene scene = new Scene(shell.root, 1440, 800);
        primaryStage.setMinWidth(MAIN_MIN_WIDTH);
        primaryStage.setMinHeight(MAIN_MIN_HEIGHT);
        primaryStage.setResizable(true);
        primaryStage.setScene(scene);
        primaryStage.setMaximized(true);
    }

    @SuppressWarnings("unchecked")
    private void wireDashboardView(LoadedView view, Button btnNavThuPhi, Button btnNavAdmin,
                                   Button btnNavCongNo, Button btnNavTraCuu) {
        TableView<TransactionRow> table = view.get("tblGiaoDichGanDay");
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

        Button btnQuickThuPhi = view.get("btnQuickThuPhi");
        Button btnQuickDuyet = view.get("btnQuickDuyetTaiKhoan");
        Button btnQuickCongNo = view.get("btnQuickCongNo");
        Button btnQuickTraCuu = view.get("btnQuickTraCuu");

        if (btnQuickThuPhi != null && btnNavThuPhi != null) btnQuickThuPhi.setOnAction(e -> btnNavThuPhi.fire());
        if (btnQuickDuyet != null && btnNavAdmin != null) btnQuickDuyet.setOnAction(e -> btnNavAdmin.fire());
        if (btnQuickCongNo != null && btnNavCongNo != null) btnQuickCongNo.setOnAction(e -> btnNavCongNo.fire());
        if (btnQuickTraCuu != null && btnNavTraCuu != null) btnQuickTraCuu.setOnAction(e -> btnNavTraCuu.fire());
    }

    private void wireProfileView(LoadedView view, String username, String roleTitle) {
        TextField txtUsername = view.get("txtUsername");
        Label lblProfileRole = view.get("lblProfileRole");
        Label lblProfileAvatar = view.get("lblProfileAvatar");
        Label lblProfileMeta = view.get("lblProfileMeta");
        Button btnSaveProfile = view.get("btnSaveProfile");
        Label lblProfileMsg = view.get("lblProfileMessage");
        Button btnChangePass = view.get("btnChangePassword");
        Label lblPassMsg = view.get("lblPasswordMessage");

        if (txtUsername != null && username != null) txtUsername.setText(username);
        if (lblProfileRole != null) lblProfileRole.setText(roleTitle);
        if (lblProfileAvatar != null && username != null && username.length() >= 2) {
            lblProfileAvatar.setText(username.substring(0, 2).toUpperCase());
        }
        if (lblProfileMeta != null && username != null) {
            lblProfileMeta.setText("Tên đăng nhập: " + username + "  •  Vai trò: " + roleTitle);
        }
        if (btnSaveProfile != null) {
            btnSaveProfile.setOnAction(e -> showInlineMessage(lblProfileMsg,
                "Đã lưu thay đổi thông tin cá nhân thành công.", "alert-success"));
        }
        if (btnChangePass != null) {
            btnChangePass.setOnAction(e -> showInlineMessage(lblPassMsg,
                "Đổi mật khẩu thành công.", "alert-success"));
        }
    }

    private String resolveRoleTitle(String username) {
        if (username == null) return "Trưởng BQT";
        String lower = username.toLowerCase();
        if (lower.contains("thu_quy") || lower.contains("thuquy")) return "Thủ quỹ";
        if (lower.contains("member") || lower.contains("bqt_")) return "Thành viên BQT";
        return "Trưởng BQT";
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

        Label lblInfo = new Label("Chức năng này đang được hoàn thiện giao diện và sẽ sớm được cập nhật.");
        lblInfo.getStyleClass().add("alert-info");
        lblInfo.setMaxWidth(Double.MAX_VALUE);
        lblInfo.setWrapText(true);

        card.getChildren().addAll(lblTitle, lblSub, lblInfo);
        page.getChildren().add(card);
        return page;
    }

    private TableCell<TransactionRow, String> createBadgeCell(java.util.function.Function<String, String> styleResolver) {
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

    private void showInlineMessage(Label label, String text, String styleClass) {
        if (label == null) return;
        label.getStyleClass().removeAll("alert-danger", "alert-success", "alert-info", "alert-warning");
        label.getStyleClass().add(styleClass);
        label.setText(text);
        label.setVisible(true);
        label.setManaged(true);
    }

    private void setHeader(Label titleLbl, Label subLbl, String title, String subtitle) {
        if (titleLbl != null) titleLbl.setText(title);
        if (subLbl != null) subLbl.setText(subtitle);
    }

    private void setAuthScene(Parent root) {
        Scene scene = new Scene(root, AUTH_WIDTH, AUTH_HEIGHT);
        primaryStage.setMaximized(false);
        primaryStage.setMinWidth(AUTH_WIDTH);
        primaryStage.setMinHeight(AUTH_HEIGHT);
        primaryStage.setScene(scene);
        primaryStage.sizeToScene();
        primaryStage.centerOnScreen();
    }

    private void setActiveNav(List<Button> buttons, Button active) {
        for (Button btn : buttons) {
            if (btn == null) continue;
            btn.getStyleClass().removeAll("nav-btn", "nav-btn-active");
            btn.getStyleClass().add(btn == active ? "nav-btn-active" : "nav-btn");
        }
    }

    private LoadedView loadFxml(String resourcePath) {
        URL url = getClass().getResource(resourcePath);
        if (url == null) {
            throw new IllegalStateException("Không tìm thấy tệp FXML: " + resourcePath);
        }
        try {
            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();
            return new LoadedView(root, loader.getNamespace());
        } catch (IOException e) {
            throw new RuntimeException("Lỗi nạp tệp FXML " + resourcePath + ": " + e.getMessage(), e);
        }
    }

    private static class LoadedView {
        final Parent root;
        final Map<String, Object> namespace;

        LoadedView(Parent root, Map<String, Object> namespace) {
            this.root = root;
            this.namespace = namespace;
        }

        @SuppressWarnings("unchecked")
        <T> T get(String fxId) {
            return (T) namespace.get(fxId);
        }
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

    public static void main(String[] args) {
        launch(args);
    }
}
