package controllers;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import models.HoKhau;
import services.HoKhauService;
import utils.SessionManager;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class HoKhauController {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DecimalFormat AREA_FMT;

    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.forLanguageTag("vi-VN"));
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        AREA_FMT = new DecimalFormat("#,##0.00", symbols);
    }

    @FXML private TextField txtKeyword;
    @FXML private ComboBox<String> cbTrangThaiFilter;
    @FXML private Label lblTongSoHo;
    @FXML private TableView<HoKhau> tblHoKhau;
    @FXML private TableColumn<HoKhau, String> colMaCanHo;
    @FXML private TableColumn<HoKhau, String> colTenChuHo;
    @FXML private TableColumn<HoKhau, String> colDienTich;
    @FXML private TableColumn<HoKhau, String> colSoDienThoai;
    @FXML private TableColumn<HoKhau, String> colNgayLap;
    @FXML private TableColumn<HoKhau, String> colTrangThai;

    @FXML private Label lblFormTitle;
    @FXML private TextField txtMaCanHo;
    @FXML private TextField txtTenChuHo;
    @FXML private Label lblChuHoHint;
    @FXML private TextField txtDienTich;
    @FXML private TextField txtSoDienThoai;
    @FXML private DatePicker dpNgayLap;
    @FXML private Button btnSave;
    @FXML private Button btnDeactivate;

    private final HoKhauService hoKhauService = new HoKhauService();
    private final ObservableList<HoKhau> hoKhauList = FXCollections.observableArrayList();
    private HoKhau selectedHoKhau = null;

    @FXML
    public void initialize() {
        if (!hasPermission()) {
            showAlert(Alert.AlertType.ERROR, "Không có quyền", "Chức năng Hộ gia đình chỉ dành cho Trưởng BQT và Thành viên BQT.");
            return;
        }

        cbTrangThaiFilter.setItems(FXCollections.observableArrayList(
            "Tất cả (Đang ở / Ngừng sử dụng)", "DANG_O", "NGUNG_SU_DUNG"
        ));
        cbTrangThaiFilter.getSelectionModel().selectFirst();

        colMaCanHo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMaCanHo()));
        colTenChuHo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTenChuHo()));
        colDienTich.setCellValueFactory(c -> new SimpleStringProperty(
            c.getValue().getDienTich() != null ? AREA_FMT.format(c.getValue().getDienTich()) : "0,00"
        ));
        colSoDienThoai.setCellValueFactory(c -> new SimpleStringProperty(
            c.getValue().getSoDienThoai() != null ? c.getValue().getSoDienThoai() : ""
        ));
        colNgayLap.setCellValueFactory(c -> new SimpleStringProperty(
            c.getValue().getNgayLap() != null ? c.getValue().getNgayLap().format(DATE_FMT) : ""
        ));
        colTrangThai.setCellValueFactory(c -> new SimpleStringProperty(
            c.getValue().isDangO() ? "Đang ở" : "Ngừng sử dụng"
        ));

        tblHoKhau.setItems(hoKhauList);
        tblHoKhau.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                populateForm(newVal);
            }
        });

        onNewHoKhau();
        loadData();
    }

    private boolean hasPermission() {
        return SessionManager.hasRole("TRUONG_BQT") || SessionManager.hasRole("THANH_VIEN_BQT");
    }

    @FXML
    public void onSearch() {
        loadData();
    }

    @FXML
    public void onNewHoKhau() {
        selectedHoKhau = null;
        tblHoKhau.getSelectionModel().clearSelection();
        lblFormTitle.setText("Thêm Hộ gia đình mới");
        txtMaCanHo.clear();
        txtTenChuHo.clear();
        txtTenChuHo.setEditable(true);
        txtTenChuHo.setStyle("");
        lblChuHoHint.setText("Nhập tên chủ hộ dự kiến (sẽ tự đồng bộ khi có nhân khẩu Chủ hộ)");
        txtDienTich.clear();
        txtSoDienThoai.clear();
        dpNgayLap.setValue(LocalDate.now());
        btnSave.setText("Thêm hộ mới");
        btnDeactivate.setDisable(true);
    }

    @FXML
    public void onSave() {
        if (!hasPermission()) return;
        if (!validateForm()) return;

        try {
            String maCanHo = txtMaCanHo.getText().trim();
            String tenChuHo = txtTenChuHo.getText().trim();
            BigDecimal dienTich = new BigDecimal(txtDienTich.getText().trim().replace(",", "."));
            String sdt = txtSoDienThoai.getText() != null ? txtSoDienThoai.getText().trim() : "";
            LocalDate ngayLap = dpNgayLap.getValue();

            if (selectedHoKhau == null) {
                HoKhau hk = new HoKhau();
                hk.setMaCanHo(maCanHo);
                hk.setTenChuHo(tenChuHo);
                hk.setDienTich(dienTich);
                hk.setSoDienThoai(sdt.isEmpty() ? null : sdt);
                hk.setNgayLap(ngayLap);
                hk.setTrangThai("DANG_O");
                hoKhauService.createHoKhau(hk);
                showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã thêm hộ gia đình căn hộ " + maCanHo + ".");
            } else {
                // Tạo object mới thay vì sửa trực tiếp item đang hiển thị trên TableView
                HoKhau updated = new HoKhau();
                updated.setId(selectedHoKhau.getId());
                updated.setTrangThai(selectedHoKhau.getTrangThai());
                updated.setMaCanHo(maCanHo);
                updated.setTenChuHo(tenChuHo);
                updated.setDienTich(dienTich);
                updated.setSoDienThoai(sdt.isEmpty() ? null : sdt);
                updated.setNgayLap(ngayLap);
                hoKhauService.updateHoKhau(updated);
                showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã cập nhật hộ gia đình căn hộ " + maCanHo + ".");
            }
            loadData();
            onNewHoKhau();
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi lưu Hộ gia đình", e.getMessage());
        }
    }

    @FXML
    public void onDeactivate() {
        if (!hasPermission() || selectedHoKhau == null) return;
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận ngừng sử dụng / xóa hộ");
        confirm.setHeaderText("Hộ căn hộ " + selectedHoKhau.getMaCanHo() + " – Chủ hộ: " + selectedHoKhau.getTenChuHo());
        confirm.setContentText("Nếu hộ đã phát sinh phiếu thu hoặc nhân khẩu, hệ thống sẽ chuyển trạng thái sang NGUNG_SU_DUNG để bảo toàn dữ liệu.");
        Optional<ButtonType> res = confirm.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                boolean hardDeleted = hoKhauService.deactivateOrDeleteHoKhau(
                    selectedHoKhau.getId(), "Ngừng sử dụng / xóa từ màn hình UC04"
                );
                showAlert(
                    Alert.AlertType.INFORMATION,
                    "Hoàn tất",
                    hardDeleted ? "Đã xóa vĩnh viễn hộ chưa phát sinh dữ liệu." : "Đã chuyển hộ sang trạng thái Ngừng sử dụng."
                );
                loadData();
                onNewHoKhau();
            } catch (Exception e) {
                showAlert(Alert.AlertType.ERROR, "Lỗi thao tác", e.getMessage());
            }
        }
    }

    private boolean validateForm() {
        String maCanHo = txtMaCanHo.getText() != null ? txtMaCanHo.getText().trim() : "";
        String tenChuHo = txtTenChuHo.getText() != null ? txtTenChuHo.getText().trim() : "";
        String dienTichRaw = txtDienTich.getText() != null ? txtDienTich.getText().trim().replace(",", ".") : "";
        String sdt = txtSoDienThoai.getText() != null ? txtSoDienThoai.getText().trim() : "";
        LocalDate ngayLap = dpNgayLap.getValue();

        if (maCanHo.isEmpty() || tenChuHo.isEmpty() || dienTichRaw.isEmpty() || ngayLap == null) {
            showAlert(Alert.AlertType.WARNING, "Thiếu thông tin", "Vui lòng nhập đầy đủ Mã căn hộ, Tên chủ hộ, Diện tích và Ngày lập.");
            return false;
        }
        try {
            if (new BigDecimal(dienTichRaw).compareTo(BigDecimal.ZERO) <= 0) {
                showAlert(Alert.AlertType.WARNING, "Sai định dạng", "Diện tích phải lớn hơn 0.");
                return false;
            }
        } catch (NumberFormatException ex) {
            showAlert(Alert.AlertType.WARNING, "Sai định dạng", "Diện tích phải là số hợp lệ lớn hơn 0.");
            return false;
        }
        if (!sdt.isEmpty() && !sdt.matches("\\d{10}")) {
            showAlert(Alert.AlertType.WARNING, "Sai định dạng", "Số điện thoại phải gồm đúng 10 chữ số (hoặc để trống).");
            return false;
        }
        return true;
    }

    private void loadData() {
        try {
            String keyword = txtKeyword.getText();
            String filter = cbTrangThaiFilter.getValue();
            String statusParam = ("DANG_O".equals(filter) || "NGUNG_SU_DUNG".equals(filter)) ? filter : "ALL";
            List<HoKhau> data = hoKhauService.getAllHoKhau(keyword, statusParam);
            hoKhauList.setAll(data);
            if (lblTongSoHo != null) {
                lblTongSoHo.setText("Tổng: " + data.size() + " hộ");
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi tải dữ liệu", e.getMessage());
        }
    }

    private void populateForm(HoKhau hk) {
        selectedHoKhau = hk;
        lblFormTitle.setText("Chi tiết / Sửa hộ gia đình");
        txtMaCanHo.setText(hk.getMaCanHo());
        txtTenChuHo.setText(hk.getTenChuHo());

        boolean hasChuHo = hoKhauService.hasChuHoNhanKhau(hk.getId());
        txtTenChuHo.setEditable(!hasChuHo);
        txtTenChuHo.setStyle(hasChuHo ? "-fx-background-color: #EEF2F6;" : "");
        lblChuHoHint.setText(hasChuHo
            ? "Đã có nhân khẩu Chủ hộ — đổi chủ hộ tại màn hình Nhân khẩu (UC05)"
            : "Chưa có nhân khẩu Chủ hộ — có thể sửa tên chủ hộ trực tiếp");

        txtDienTich.setText(hk.getDienTich() != null ? hk.getDienTich().toPlainString() : "");
        txtSoDienThoai.setText(hk.getSoDienThoai() != null ? hk.getSoDienThoai() : "");
        dpNgayLap.setValue(hk.getNgayLap());
        btnSave.setText("Lưu cập nhật");
        btnDeactivate.setDisable(!hk.isDangO());
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
