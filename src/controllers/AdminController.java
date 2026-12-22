package controllers;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import models.AuditLog;
import models.User;
import services.AuditLogService;
import services.AuthService;
import utils.SessionManager;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Controller dùng chung cho:
 * - AdminAccountView.fxml (UC15a: Quản trị tài khoản, Duyệt CHO_DUYET, Đổi vai trò, Khóa/Mở khóa)
 * - AuditLogView.fxml (UC15b: Nhật ký thao tác hệ thống chỉ đọc)
 */
public class AdminController {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final AuthService authService = new AuthService();
    private final AuditLogService auditLogService = new AuditLogService();

    // =========================================================================
    // FXML UC15a (AdminAccountView.fxml)
    // =========================================================================
    @FXML private TextField txtKeywordUser;
    @FXML private ComboBox<String> cbRoleFilter;
    @FXML private ComboBox<String> cbStatusFilter;
    @FXML private Button btnSearchUsers;
    @FXML private Button btnRefreshUsers;

    @FXML private Label lblCountHoatDong;
    @FXML private Label lblCountChoDuyet;
    @FXML private Label lblCountBiKhoa;

    @FXML private TableView<User> tblUsers;
    @FXML private TableColumn<User, String> colUsername;
    @FXML private TableColumn<User, String> colHoTen;
    @FXML private TableColumn<User, String> colChucVu;
    @FXML private TableColumn<User, String> colRole;
    @FXML private TableColumn<User, String> colTrangThai;
    @FXML private TableColumn<User, String> colEmail;

    @FXML private Button btnApproveUser;
    @FXML private Button btnOpenChangeRole;
    @FXML private Button btnToggleLockUser;
    @FXML private Label lblSelectedUserHint;

    @FXML private VBox paneConfirmChangeRole;
    @FXML private Label lblChangeRoleTitle;
    @FXML private TextField txtCurrentRole;
    @FXML private ComboBox<String> cbNewRole;
    @FXML private TextField txtChangeRoleReason;
    @FXML private Button btnConfirmChangeRole;
    @FXML private Button btnCancelChangeRole;

    // =========================================================================
    // FXML UC15b (AuditLogView.fxml)
    // =========================================================================
    @FXML private ComboBox<User> cbLogUser;
    @FXML private ComboBox<String> cbLogAction;
    @FXML private DatePicker dpLogTuNgay;
    @FXML private DatePicker dpLogDenNgay;
    @FXML private Button btnFilterLogs;
    @FXML private Button btnResetLogFilter;

    @FXML private TableView<AuditLog> tblAuditLogs;
    @FXML private TableColumn<AuditLog, String> colLogTime;
    @FXML private TableColumn<AuditLog, String> colLogUser;
    @FXML private TableColumn<AuditLog, String> colLogAction;
    @FXML private TableColumn<AuditLog, String> colLogTarget;
    @FXML private TableColumn<AuditLog, String> colLogDetail;
    @FXML private Label lblAuditLogFooter;

    private final ObservableList<User> userRows = FXCollections.observableArrayList();
    private final ObservableList<AuditLog> logRows = FXCollections.observableArrayList();
    private final Map<Integer, String> userDisplayMap = new HashMap<>();

    private User selectedUser = null;

    @FXML
    public void initialize() {
        if (!hasAdminPermission()) {
            showAlert(Alert.AlertType.ERROR, "Không có quyền truy cập",
                    "Chức năng Quản trị tài khoản và Nhật ký hệ thống chỉ dành cho Trưởng BQT (TRUONG_BQT).");
            return;
        }

        if (tblUsers != null) {
            initAdminAccountView();
        }
        if (tblAuditLogs != null) {
            initAuditLogView();
        }
    }

    private boolean hasAdminPermission() {
        return SessionManager.hasRole(AuthService.ROLE_TRUONG_BQT);
    }

    // =========================================================================
    // UC15a: Quản trị Tài khoản (AdminAccountView.fxml)
    // =========================================================================

    private void initAdminAccountView() {
        cbRoleFilter.setItems(FXCollections.observableArrayList(
                "ALL", AuthService.ROLE_TRUONG_BQT, AuthService.ROLE_THANH_VIEN_BQT, AuthService.ROLE_THU_QUY
        ));
        cbRoleFilter.setConverter(new SimpleCodeConverter(code ->
                "ALL".equals(code) ? "Tất cả vai trò" : AuthController.formatRoleLabel(code)));
        cbRoleFilter.getSelectionModel().select("ALL");

        cbStatusFilter.setItems(FXCollections.observableArrayList(
                "ALL", AuthService.STATUS_CHO_DUYET, AuthService.STATUS_HOAT_DONG, AuthService.STATUS_BI_KHOA
        ));
        cbStatusFilter.setConverter(new SimpleCodeConverter(code ->
                "ALL".equals(code) ? "Tất cả trạng thái" : formatStatusLabel(code)));
        cbStatusFilter.getSelectionModel().select("ALL");

        cbNewRole.setItems(FXCollections.observableArrayList(
                AuthService.ROLE_TRUONG_BQT, AuthService.ROLE_THANH_VIEN_BQT, AuthService.ROLE_THU_QUY
        ));
        cbNewRole.setConverter(new SimpleCodeConverter(AuthController::formatRoleLabel));

        colUsername.setCellValueFactory(c -> new SimpleStringProperty(nullToEmpty(c.getValue().getUsername())));
        colHoTen.setCellValueFactory(c -> new SimpleStringProperty(nullToEmpty(c.getValue().getHoTen())));
        colChucVu.setCellValueFactory(c -> new SimpleStringProperty(nullToEmpty(c.getValue().getChucVu())));

        colRole.setCellValueFactory(c -> new SimpleStringProperty(AuthController.formatRoleLabel(c.getValue().getRole())));
        colRole.setCellFactory(col -> createBadgeCell(val -> {
            if ("Trưởng BQT".equals(val)) return "badge-navy";
            if ("Thủ quỹ".equals(val)) return "badge-info";
            return "badge-neutral";
        }));

        colTrangThai.setCellValueFactory(c -> new SimpleStringProperty(formatStatusLabel(c.getValue().getTrangThai())));
        colTrangThai.setCellFactory(col -> createBadgeCell(val -> {
            if ("Hoạt động".equals(val)) return "badge-success";
            if ("Chờ duyệt".equals(val)) return "badge-warning";
            return "badge-danger";
        }));

        colEmail.setCellValueFactory(c -> new SimpleStringProperty(nullToEmpty(c.getValue().getEmail())));
        tblUsers.setItems(userRows);

        tblUsers.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            selectedUser = newVal;
            updateActionButtons();
            setVisibleManaged(paneConfirmChangeRole, false);
        });

        loadUsers();
    }

    private void loadUsers() {
        if (!hasAdminPermission()) return;
        try {
            List<User> allUsers = authService.getAllUsers(null, "ALL", "ALL");
            long cntActive = allUsers.stream().filter(u -> AuthService.STATUS_HOAT_DONG.equalsIgnoreCase(u.getTrangThai())).count();
            long cntPending = allUsers.stream().filter(u -> AuthService.STATUS_CHO_DUYET.equalsIgnoreCase(u.getTrangThai())).count();
            long cntLocked = allUsers.stream().filter(u -> AuthService.STATUS_BI_KHOA.equalsIgnoreCase(u.getTrangThai())).count();

            if (lblCountHoatDong != null) lblCountHoatDong.setText(cntActive + " Hoạt động");
            if (lblCountChoDuyet != null) lblCountChoDuyet.setText(cntPending + " Chờ duyệt");
            if (lblCountBiKhoa != null) lblCountBiKhoa.setText(cntLocked + " Bị khóa");

            List<User> filtered = authService.getAllUsers(
                    txtKeywordUser != null ? txtKeywordUser.getText() : null,
                    cbRoleFilter != null ? cbRoleFilter.getValue() : "ALL",
                    cbStatusFilter != null ? cbStatusFilter.getValue() : "ALL"
            );
            userRows.setAll(filtered);
            selectedUser = null;
            tblUsers.getSelectionModel().clearSelection();
            setVisibleManaged(paneConfirmChangeRole, false);
            updateActionButtons();
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi tải danh sách tài khoản", e.getMessage());
        }
    }

    private void updateActionButtons() {
        if (selectedUser == null) {
            btnApproveUser.setDisable(true);
            btnOpenChangeRole.setDisable(true);
            btnToggleLockUser.setDisable(true);
            btnToggleLockUser.setText("Khóa / Mở khóa");
            lblSelectedUserHint.setText("Chọn một tài khoản trong bảng để thao tác quản trị");
            return;
        }

        boolean isSelf = SessionManager.getCurrentUser() != null
                && selectedUser.getId() == SessionManager.getCurrentUser().getId();
        boolean isPending = AuthService.STATUS_CHO_DUYET.equalsIgnoreCase(selectedUser.getTrangThai());
        boolean isLocked = AuthService.STATUS_BI_KHOA.equalsIgnoreCase(selectedUser.getTrangThai());

        btnApproveUser.setDisable(!isPending);
        btnOpenChangeRole.setDisable(isSelf);
        btnToggleLockUser.setDisable(isSelf || isPending);
        btnToggleLockUser.setText(isLocked ? "Mở khóa tài khoản" : "Khóa tài khoản");

        String hint = "Đang chọn: " + selectedUser.getUsername() + " (" + selectedUser.getHoTen() + ")";
        if (isSelf) {
            hint += " — Tài khoản đang đăng nhập (chặn tự khóa / tự hạ quyền)";
        }
        lblSelectedUserHint.setText(hint);
    }

    @FXML
    public void onSearchUsers() {
        loadUsers();
    }

    @FXML
    public void onRefreshUsers() {
        if (txtKeywordUser != null) txtKeywordUser.clear();
        if (cbRoleFilter != null) cbRoleFilter.getSelectionModel().select("ALL");
        if (cbStatusFilter != null) cbStatusFilter.getSelectionModel().select("ALL");
        loadUsers();
    }

    @FXML
    public void onApproveUser() {
        if (!hasAdminPermission() || selectedUser == null) return;
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Xác nhận phê duyệt kích hoạt tài khoản '" + selectedUser.getUsername()
                        + "' (" + selectedUser.getHoTen() + ")?",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setTitle("Phê duyệt tài khoản");
        confirm.setHeaderText(null);
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }

        try {
            User updated = authService.approveUser(selectedUser.getId());
            showAlert(Alert.AlertType.INFORMATION, "Phê duyệt thành công",
                    "Tài khoản '" + updated.getUsername() + "' đã được kích hoạt (HOAT_DONG).");
            loadUsers();
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi phê duyệt tài khoản", e.getMessage());
        }
    }

    @FXML
    public void onOpenChangeRole() {
        if (!hasAdminPermission() || selectedUser == null) return;
        lblChangeRoleTitle.setText("Đổi vai trò tài khoản: " + selectedUser.getUsername()
                + " (" + selectedUser.getHoTen() + ")");
        txtCurrentRole.setText(AuthController.formatRoleLabel(selectedUser.getRole())
                + " (" + selectedUser.getRole() + ")");
        cbNewRole.setValue(selectedUser.getRole());
        txtChangeRoleReason.clear();
        setVisibleManaged(paneConfirmChangeRole, true);
    }

    @FXML
    public void onConfirmChangeRole() {
        if (!hasAdminPermission() || selectedUser == null) return;
        String newRole = cbNewRole.getValue();
        String reason = txtChangeRoleReason.getText();
        if (newRole == null || newRole.isBlank()) {
            showAlert(Alert.AlertType.WARNING, "Thiếu thông tin", "Vui lòng chọn vai trò mới.");
            return;
        }

        try {
            User updated = authService.changeUserRole(selectedUser.getId(), newRole, reason);
            showAlert(Alert.AlertType.INFORMATION, "Đổi vai trò thành công",
                    "Đã đổi vai trò tài khoản '" + updated.getUsername() + "' sang "
                            + AuthController.formatRoleLabel(updated.getRole())
                            + " (hiệu lực từ phiên đăng nhập tiếp theo).");
            setVisibleManaged(paneConfirmChangeRole, false);
            loadUsers();
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi đổi vai trò", e.getMessage());
        }
    }

    @FXML
    public void onCancelChangeRole() {
        setVisibleManaged(paneConfirmChangeRole, false);
        txtChangeRoleReason.clear();
    }

    @FXML
    public void onToggleLockUser() {
        if (!hasAdminPermission() || selectedUser == null) return;
        boolean currentlyLocked = AuthService.STATUS_BI_KHOA.equalsIgnoreCase(selectedUser.getTrangThai());

        if (currentlyLocked) {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    "Xác nhận mở khóa tài khoản '" + selectedUser.getUsername()
                            + "' (" + selectedUser.getHoTen() + ")?",
                    ButtonType.OK, ButtonType.CANCEL);
            confirm.setTitle("Mở khóa tài khoản");
            confirm.setHeaderText(null);
            if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
                return;
            }
            try {
                User updated = authService.unlockUser(selectedUser.getId(), "Mở khóa tài khoản bởi Trưởng BQT (UC15a)");
                showAlert(Alert.AlertType.INFORMATION, "Mở khóa thành công",
                        "Tài khoản '" + updated.getUsername() + "' đã hoạt động trở lại.");
                loadUsers();
            } catch (Exception e) {
                showAlert(Alert.AlertType.ERROR, "Lỗi mở khóa tài khoản", e.getMessage());
            }
        } else {
            TextInputDialog dialog = new TextInputDialog();
            dialog.setTitle("Khóa tài khoản");
            dialog.setHeaderText("Xác nhận khóa tài khoản '" + selectedUser.getUsername()
                    + "' (" + selectedUser.getHoTen() + ")");
            dialog.setContentText("Lý do khóa (ghi Audit Log):");
            Optional<String> reasonOpt = dialog.showAndWait();
            if (reasonOpt.isEmpty()) {
                return;
            }
            try {
                User updated = authService.lockUser(selectedUser.getId(), reasonOpt.get());
                showAlert(Alert.AlertType.INFORMATION, "Khóa tài khoản thành công",
                        "Tài khoản '" + updated.getUsername() + "' đã bị khóa (BI_KHOA).");
                loadUsers();
            } catch (Exception e) {
                showAlert(Alert.AlertType.ERROR, "Lỗi khóa tài khoản", e.getMessage());
            }
        }
    }

    // =========================================================================
    // UC15b: Nhật ký thao tác hệ thống Audit Log (AuditLogView.fxml - Read-Only)
    // =========================================================================

    private void initAuditLogView() {
        reloadLogUserOptions();

        cbLogAction.setItems(FXCollections.observableArrayList(
                "ALL",
                AuditLogService.ACTION_CREATE,
                AuditLogService.ACTION_UPDATE,
                AuditLogService.ACTION_DELETE,
                AuditLogService.ACTION_CANCEL,
                AuditLogService.ACTION_ROLE_CHANGE,
                AuditLogService.ACTION_EXPORT
        ));
        cbLogAction.setConverter(new SimpleCodeConverter(code ->
                "ALL".equals(code) ? "Tất cả hành động" : code));
        cbLogAction.getSelectionModel().select("ALL");

        colLogTime.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getThoiGian() != null ? c.getValue().getThoiGian().format(TIME_FMT) : ""));
        colLogUser.setCellValueFactory(c -> new SimpleStringProperty(
                userDisplayMap.getOrDefault(c.getValue().getUserId(), "User #" + c.getValue().getUserId())));

        colLogAction.setCellValueFactory(c -> new SimpleStringProperty(nullToEmpty(c.getValue().getHanhDong())));
        colLogAction.setCellFactory(col -> createBadgeCell(action -> {
            if (AuditLogService.ACTION_CREATE.equals(action)) return "badge-success";
            if (AuditLogService.ACTION_DELETE.equals(action) || AuditLogService.ACTION_CANCEL.equals(action)) {
                return "badge-danger";
            }
            if (AuditLogService.ACTION_ROLE_CHANGE.equals(action)) return "badge-warning";
            if (AuditLogService.ACTION_EXPORT.equals(action)) return "badge-info";
            return "badge-neutral";
        }));

        colLogTarget.setCellValueFactory(c -> {
            AuditLog log = c.getValue();
            String target = nullToEmpty(log.getDoiTuong());
            if (log.getDoiTuongId() != null) {
                target += " #" + log.getDoiTuongId();
            }
            return new SimpleStringProperty(target);
        });

        colLogDetail.setCellValueFactory(c -> new SimpleStringProperty(formatLogDetail(c.getValue())));
        colLogDetail.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setTooltip(null);
                } else {
                    setText(item);
                    Tooltip tip = new Tooltip(item);
                    tip.setWrapText(true);
                    tip.setMaxWidth(520);
                    setTooltip(tip);
                }
            }
        });

        tblAuditLogs.setItems(logRows);
        onFilterLogs();
    }

    private void reloadLogUserOptions() {
        userDisplayMap.clear();
        List<User> allUsers = authService.getAllUsers(null, "ALL", "ALL");
        for (User u : allUsers) {
            userDisplayMap.put(u.getId(), u.getUsername() + " (" + u.getHoTen() + ")");
        }

        if (cbLogUser != null) {
            User previous = cbLogUser.getValue();
            List<User> items = new ArrayList<>();
            items.add(null);
            items.addAll(allUsers);
            cbLogUser.setItems(FXCollections.observableArrayList(items));
            cbLogUser.setConverter(new StringConverter<>() {
                @Override
                public String toString(User u) {
                    if (u == null) return "Tất cả người dùng";
                    return u.getUsername() + " — " + u.getHoTen();
                }

                @Override
                public User fromString(String s) {
                    return null;
                }
            });
            if (previous != null) {
                cbLogUser.getItems().stream()
                        .filter(u -> u != null && u.getId() == previous.getId())
                        .findFirst()
                        .ifPresentOrElse(
                                u -> cbLogUser.getSelectionModel().select(u),
                                () -> cbLogUser.getSelectionModel().selectFirst()
                        );
            } else {
                cbLogUser.getSelectionModel().selectFirst();
            }
        }
    }

    public void refreshAuditLogs() {
        if (!hasAdminPermission() || tblAuditLogs == null) return;
        reloadLogUserOptions();
        onFilterLogs();
    }

    @FXML
    public void onFilterLogs() {
        if (!hasAdminPermission() || tblAuditLogs == null) return;
        LocalDate tu = dpLogTuNgay != null ? dpLogTuNgay.getValue() : null;
        LocalDate den = dpLogDenNgay != null ? dpLogDenNgay.getValue() : null;
        if (tu != null && den != null && den.isBefore(tu)) {
            showAlert(Alert.AlertType.WARNING, "Khoảng ngày không hợp lệ",
                    "Đến ngày phải lớn hơn hoặc bằng Từ ngày.");
            return;
        }

        try {
            User pickedUser = cbLogUser != null ? cbLogUser.getValue() : null;
            String action = cbLogAction != null ? cbLogAction.getValue() : "ALL";
            if ("ALL".equalsIgnoreCase(action)) {
                action = null;
            }

            List<AuditLog> logs = auditLogService.getLogs(
                    pickedUser != null ? pickedUser.getId() : null,
                    action,
                    tu,
                    den
            );
            logRows.setAll(logs);
            if (lblAuditLogFooter != null) {
                lblAuditLogFooter.setText("Hiển thị " + logs.size()
                        + " bản ghi nhật ký • Sắp xếp mới nhất trên cùng");
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi tải nhật ký hệ thống", e.getMessage());
        }
    }

    @FXML
    public void onResetLogFilter() {
        if (cbLogUser != null) cbLogUser.getSelectionModel().selectFirst();
        if (cbLogAction != null) cbLogAction.getSelectionModel().select("ALL");
        if (dpLogTuNgay != null) dpLogTuNgay.setValue(null);
        if (dpLogDenNgay != null) dpLogDenNgay.setValue(null);
        onFilterLogs();
    }

    // =========================================================================
    // Helper giao diện
    // =========================================================================

    private String formatStatusLabel(String status) {
        if (status == null) return "";
        switch (status.toUpperCase()) {
            case AuthService.STATUS_HOAT_DONG: return "Hoạt động";
            case AuthService.STATUS_CHO_DUYET: return "Chờ duyệt";
            case AuthService.STATUS_BI_KHOA: return "Bị khóa";
            default: return status;
        }
    }

    private String formatLogDetail(AuditLog log) {
        StringBuilder sb = new StringBuilder();
        if (log.getLyDo() != null && !log.getLyDo().isBlank()) {
            sb.append(log.getLyDo().trim());
        }
        if (log.getGiaTriSau() != null && !log.getGiaTriSau().isBlank()) {
            if (sb.length() > 0) sb.append(" | ");
            sb.append(log.getGiaTriSau().trim());
        } else if (log.getGiaTriTruoc() != null && !log.getGiaTriTruoc().isBlank()) {
            if (sb.length() > 0) sb.append(" | Trước: ");
            sb.append(log.getGiaTriTruoc().trim());
        }
        return sb.toString();
    }

    private String nullToEmpty(String s) {
        return s != null ? s : "";
    }

    private void setVisibleManaged(Node node, boolean visible) {
        if (node != null) {
            node.setVisible(visible);
            node.setManaged(visible);
        }
    }

    private <T> TableCell<T, String> createBadgeCell(Function<String, String> styleResolver) {
        return new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || item.isBlank()) {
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

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    private static class SimpleCodeConverter extends StringConverter<String> {
        private final Function<String, String> formatter;

        SimpleCodeConverter(Function<String, String> formatter) {
            this.formatter = formatter;
        }

        @Override
        public String toString(String code) {
            return code == null ? "" : formatter.apply(code);
        }

        @Override
        public String fromString(String s) {
            return s;
        }
    }
}