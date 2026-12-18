package controllers;

import application.Main;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import models.User;
import services.AuthService;

public class AuthController {

    private final AuthService authService = new AuthService();
    private User currentProfileUser;
    private Runnable onProfileUpdated;

    // ===== LoginView.fxml =====
    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblNotice;
    @FXML private Button btnLogin;
    @FXML private Hyperlink lnkRegister;

    // ===== RegisterView.fxml =====
    @FXML private TextField txtHoTen;
    @FXML private PasswordField txtConfirmPassword;
    @FXML private TextField txtSoDienThoai;
    @FXML private TextField txtEmail;
    @FXML private TextField txtChucVu;
    @FXML private Label lblMessage;
    @FXML private Button btnRegister;
    @FXML private Button btnBackToLogin;

    // ===== ProfileView.fxml =====
    @FXML private Label lblProfileAvatar;
    @FXML private Label lblProfileFullName;
    @FXML private Label lblProfileRole;
    @FXML private Label lblProfileMeta;
    @FXML private Label lblProfileMessage;
    @FXML private Button btnSaveProfile;
    @FXML private Button btnResetProfile;
    @FXML private PasswordField txtCurrentPassword;
    @FXML private PasswordField txtNewPassword;
    @FXML private PasswordField txtConfirmNewPassword;
    @FXML private Label lblPasswordMessage;
    @FXML private Button btnChangePassword;

    @FXML
    public void initialize() {
        if (btnLogin != null) {
            initLoginView();
        }
        if (btnRegister != null) {
            initRegisterView();
        }
        if (btnSaveProfile != null || btnChangePassword != null) {
            initProfileView();
        }
    }

    public void setOnProfileUpdated(Runnable onProfileUpdated) {
        this.onProfileUpdated = onProfileUpdated;
    }

    // ==================== UC02: ĐĂNG NHẬP ====================

    private void initLoginView() {
        hideInlineMessage(lblNotice);
        btnLogin.setOnAction(e -> handleLogin());
        if (lnkRegister != null) {
            lnkRegister.setOnAction(e -> Main.showRegisterView());
        }
    }

    private void handleLogin() {
        hideInlineMessage(lblNotice);
        String username = txtUsername != null ? txtUsername.getText() : "";
        String password = txtPassword != null ? txtPassword.getText() : "";
        try {
            authService.dangNhap(username, password);
            Main.showMainLayout();
        } catch (IllegalArgumentException | IllegalStateException e) {
            showInlineMessage(lblNotice, e.getMessage(), "alert-danger");
        } catch (RuntimeException e) {
            showInlineMessage(lblNotice, e.getMessage(), "alert-danger");
        }
    }

    // ==================== UC01: ĐĂNG KÝ ====================

    private void initRegisterView() {
        hideInlineMessage(lblMessage);
        btnRegister.setOnAction(e -> handleRegister());
        if (btnBackToLogin != null) {
            btnBackToLogin.setOnAction(e -> Main.showLoginView());
        }
    }

    private void handleRegister() {
        hideInlineMessage(lblMessage);
        String hoTen = txtHoTen != null ? txtHoTen.getText() : "";
        String username = txtUsername != null ? txtUsername.getText() : "";
        String password = txtPassword != null ? txtPassword.getText() : "";
        String confirm = txtConfirmPassword != null ? txtConfirmPassword.getText() : "";
        String phone = txtSoDienThoai != null ? txtSoDienThoai.getText() : "";
        String email = txtEmail != null ? txtEmail.getText() : "";
        String chucVu = txtChucVu != null ? txtChucVu.getText() : "";

        try {
            User created = authService.dangKy(hoTen, username, password, confirm, phone, email, chucVu);
            clearRegisterFields();
            showInlineMessage(
                    lblMessage,
                    "Đăng ký thành công! Tài khoản \"" + created.getUsername()
                            + "\" đang chờ Trưởng Ban Quản Trị phê duyệt.",
                    "alert-success"
            );
        } catch (IllegalArgumentException e) {
            showInlineMessage(lblMessage, e.getMessage(), "alert-danger");
        } catch (RuntimeException e) {
            showInlineMessage(lblMessage, e.getMessage(), "alert-danger");
        }
    }

    private void clearRegisterFields() {
        if (txtHoTen != null) txtHoTen.clear();
        if (txtUsername != null) txtUsername.clear();
        if (txtPassword != null) txtPassword.clear();
        if (txtConfirmPassword != null) txtConfirmPassword.clear();
        if (txtSoDienThoai != null) txtSoDienThoai.clear();
        if (txtEmail != null) txtEmail.clear();
        if (txtChucVu != null) txtChucVu.clear();
    }

    // ==================== UC03: HỒ SƠ & ĐỔI MẬT KHẨU ====================

    private void initProfileView() {
        hideInlineMessage(lblProfileMessage);
        hideInlineMessage(lblPasswordMessage);
        loadProfileData();

        if (btnSaveProfile != null) {
            btnSaveProfile.setOnAction(e -> handleSaveProfile());
        }
        if (btnResetProfile != null) {
            btnResetProfile.setOnAction(e -> {
                populateProfileFields(currentProfileUser);
                hideInlineMessage(lblProfileMessage);
            });
        }
        if (btnChangePassword != null) {
            btnChangePassword.setOnAction(e -> handleChangePassword());
        }
    }

    private void loadProfileData() {
        try {
            currentProfileUser = authService.xemThongTin();
            populateProfileFields(currentProfileUser);
        } catch (SecurityException e) {
            authService.dangXuat();
            Main.showLoginView();
        } catch (RuntimeException e) {
            showInlineMessage(lblProfileMessage, e.getMessage(), "alert-danger");
        }
    }

    private void populateProfileFields(User user) {
        if (user == null) {
            return;
        }
        String roleLabel = formatRoleLabel(user.getRole());
        String chucVuDisplay = (user.getChucVu() != null && !user.getChucVu().isBlank())
                ? user.getChucVu()
                : roleLabel;

        if (lblProfileAvatar != null) lblProfileAvatar.setText(buildAvatarInitials(user));
        if (lblProfileFullName != null) lblProfileFullName.setText(nullToEmpty(user.getHoTen()));
        if (lblProfileRole != null) lblProfileRole.setText(roleLabel);
        if (lblProfileMeta != null) {
            lblProfileMeta.setText("Tên đăng nhập: " + nullToEmpty(user.getUsername())
                    + "  •  Chức vụ: " + chucVuDisplay);
        }

        if (txtUsername != null) txtUsername.setText(nullToEmpty(user.getUsername()));
        if (txtHoTen != null) txtHoTen.setText(nullToEmpty(user.getHoTen()));
        if (txtSoDienThoai != null) txtSoDienThoai.setText(nullToEmpty(user.getSoDienThoai()));
        if (txtEmail != null) txtEmail.setText(nullToEmpty(user.getEmail()));
        if (txtChucVu != null) txtChucVu.setText(chucVuDisplay);
    }

    private void handleSaveProfile() {
        hideInlineMessage(lblProfileMessage);
        String hoTen = txtHoTen != null ? txtHoTen.getText() : "";
        String phone = txtSoDienThoai != null ? txtSoDienThoai.getText() : "";
        String email = txtEmail != null ? txtEmail.getText() : "";

        try {
            currentProfileUser = authService.capNhatThongTin(hoTen, phone, email);
            populateProfileFields(currentProfileUser);
            if (onProfileUpdated != null) {
                onProfileUpdated.run();
            }
            showInlineMessage(lblProfileMessage, "Đã lưu thay đổi thông tin cá nhân thành công.", "alert-success");
        } catch (SecurityException e) {
            authService.dangXuat();
            Main.showLoginView();
        } catch (IllegalArgumentException | IllegalStateException e) {
            showInlineMessage(lblProfileMessage, e.getMessage(), "alert-danger");
        } catch (RuntimeException e) {
            showInlineMessage(lblProfileMessage, e.getMessage(), "alert-danger");
        }
    }

    private void handleChangePassword() {
        hideInlineMessage(lblPasswordMessage);
        String currentPass = txtCurrentPassword != null ? txtCurrentPassword.getText() : "";
        String newPass = txtNewPassword != null ? txtNewPassword.getText() : "";
        String confirmPass = txtConfirmNewPassword != null ? txtConfirmNewPassword.getText() : "";

        try {
            authService.doiMatKhau(currentPass, newPass, confirmPass);
            if (txtCurrentPassword != null) txtCurrentPassword.clear();
            if (txtNewPassword != null) txtNewPassword.clear();
            if (txtConfirmNewPassword != null) txtConfirmNewPassword.clear();
            showInlineMessage(lblPasswordMessage, "Đổi mật khẩu thành công.", "alert-success");
        } catch (SecurityException e) {
            authService.dangXuat();
            Main.showLoginView();
        } catch (IllegalArgumentException | IllegalStateException e) {
            showInlineMessage(lblPasswordMessage, e.getMessage(), "alert-danger");
        } catch (RuntimeException e) {
            showInlineMessage(lblPasswordMessage, e.getMessage(), "alert-danger");
        }
    }

    // ==================== TIỆN ÍCH DÙNG CHUNG ====================

    public static String formatRoleLabel(String role) {
        if (role == null) {
            return "Thành viên BQT";
        }
        if (AuthService.ROLE_TRUONG_BQT.equalsIgnoreCase(role)) {
            return "Trưởng BQT";
        }
        if (AuthService.ROLE_THU_QUY.equalsIgnoreCase(role)) {
            return "Thủ quỹ";
        }
        return "Thành viên BQT";
    }

    public static String buildAvatarInitials(User user) {
        if (user == null) {
            return "BM";
        }
        String hoTen = user.getHoTen();
        if (hoTen != null && !hoTen.trim().isEmpty()) {
            String[] parts = hoTen.trim().split("\\s+");
            if (parts.length >= 2) {
                return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
            }
            String single = parts[0];
            return single.substring(0, Math.min(2, single.length())).toUpperCase();
        }
        String username = user.getUsername();
        if (username != null && !username.isBlank()) {
            return username.substring(0, Math.min(2, username.length())).toUpperCase();
        }
        return "BM";
    }

    private void showInlineMessage(Label label, String text, String styleClass) {
        if (label == null) {
            return;
        }
        label.getStyleClass().removeAll("alert-danger", "alert-success", "alert-info", "alert-warning");
        label.getStyleClass().add(styleClass);
        label.setText(text);
        label.setVisible(true);
        label.setManaged(true);
    }

    private void hideInlineMessage(Label label) {
        if (label == null) {
            return;
        }
        label.setText("");
        label.setVisible(false);
        label.setManaged(false);
    }

    private String nullToEmpty(String value) {
        return value != null ? value : "";
    }
}