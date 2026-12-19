package controllers;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import models.HoKhau;
import models.NhanKhau;
import services.HoKhauService;
import services.NhanKhauService;
import utils.SessionManager;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class NhanKhauController {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @FXML private ComboBox<HoKhau> cbHoKhau;
    @FXML private TableView<NhanKhau> tblNhanKhau;
    @FXML private TableColumn<NhanKhau, String> colHoTen;
    @FXML private TableColumn<NhanKhau, String> colNgaySinh;
    @FXML private TableColumn<NhanKhau, String> colGioiTinh;
    @FXML private TableColumn<NhanKhau, String> colCccd;
    @FXML private TableColumn<NhanKhau, String> colQuanHe;
    @FXML private TableColumn<NhanKhau, String> colNgheNghiep;
    @FXML private TableColumn<NhanKhau, String> colTrangThai;

    @FXML private Label lblFormTitle;
    @FXML private TextField txtHoTen;
    @FXML private DatePicker dpNgaySinh;
    @FXML private ComboBox<String> cbGioiTinh;
    @FXML private TextField txtCccd;
    @FXML private ComboBox<String> cbQuanHe;
    @FXML private TextField txtNgheNghiep;
    @FXML private ComboBox<String> cbTrangThai;
    @FXML private Button btnSave;
    @FXML private Button btnDelete;

    @FXML private VBox paneDoiChuHo;
    @FXML private ComboBox<NhanKhau> cbChuHoMoi;
    @FXML private ComboBox<String> cbQuanHeMoiChoChuHoCu;

    private final HoKhauService hoKhauService = new HoKhauService();
    private final NhanKhauService nhanKhauService = new NhanKhauService();
    private final ObservableList<NhanKhau> residentList = FXCollections.observableArrayList();
    private NhanKhau selectedNhanKhau = null;

    @FXML
    public void initialize() {
        if (!hasPermission()) {
            showAlert(Alert.AlertType.ERROR, "Không có quyền", "Chức năng Nhân khẩu chỉ dành cho Trưởng BQT và Thành viên BQT.");
            return;
        }

        cbGioiTinh.setItems(FXCollections.observableArrayList("NAM", "NU"));
        cbGioiTinh.getSelectionModel().selectFirst();

        cbQuanHe.setItems(FXCollections.observableArrayList(
            "Chủ hộ", "Vợ/Chồng", "Con", "Bố/Mẹ", "Anh/Chị/Em", "Thành viên", "Tạm trú", "Khác"
        ));
        cbQuanHe.setEditable(true);
        cbQuanHe.getSelectionModel().select("Thành viên");

        cbTrangThai.setItems(FXCollections.observableArrayList("THUONG_TRU", "TAM_TRU", "TAM_VANG"));
        cbTrangThai.getSelectionModel().selectFirst();

        cbQuanHeMoiChoChuHoCu.setItems(FXCollections.observableArrayList("Vợ/Chồng", "Bố/Mẹ", "Con", "Thành viên"));
        cbQuanHeMoiChoChuHoCu.getSelectionModel().select("Thành viên");

        setupHoKhauCombo();
        setupChuHoMoiCombo();
        setupTable();

        paneDoiChuHo.setVisible(false);
        paneDoiChuHo.setManaged(false);

        loadHoKhauList();
        onNewNhanKhau();
    }

    private boolean hasPermission() {
        return SessionManager.hasRole("TRUONG_BQT") || SessionManager.hasRole("THANH_VIEN_BQT");
    }

    private void setupHoKhauCombo() {
        cbHoKhau.setConverter(new StringConverter<>() {
            @Override
            public String toString(HoKhau hk) {
                if (hk == null) return "";
                return hk.getMaCanHo() + " — " + hk.getTenChuHo() + " (" + hk.getDienTich() + " m² • " + hk.getSoNhanKhau() + " nhân khẩu)";
            }

            @Override
            public HoKhau fromString(String s) {
                return null;
            }
        });
        cbHoKhau.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                loadResidents(newVal.getId());
                onNewNhanKhau();
            }
        });
    }

    private void setupChuHoMoiCombo() {
        cbChuHoMoi.setConverter(new StringConverter<>() {
            @Override
            public String toString(NhanKhau nk) {
                if (nk == null) return "";
                String cccd = nk.getCccd() != null ? nk.getCccd() : "Trẻ nhỏ";
                return nk.getHoTen() + " (" + nk.getQuanHeChuHo() + " — CCCD " + cccd + ")";
            }

            @Override
            public NhanKhau fromString(String s) {
                return null;
            }
        });
    }

    private void setupTable() {
        colHoTen.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getHoTen()));
        colNgaySinh.setCellValueFactory(c -> new SimpleStringProperty(
            c.getValue().getNgaySinh() != null ? c.getValue().getNgaySinh().format(DATE_FMT) : ""
        ));
        colGioiTinh.setCellValueFactory(c -> new SimpleStringProperty(
            "NAM".equals(c.getValue().getGioiTinh()) ? "Nam" : "Nữ"
        ));
        colCccd.setCellValueFactory(c -> new SimpleStringProperty(
            c.getValue().getCccd() != null ? c.getValue().getCccd() : "(Trẻ nhỏ — NULL)"
        ));
        colQuanHe.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getQuanHeChuHo()));
        colNgheNghiep.setCellValueFactory(c -> new SimpleStringProperty(
            c.getValue().getNgheNghiep() != null ? c.getValue().getNgheNghiep() : ""
        ));
        colTrangThai.setCellValueFactory(c -> new SimpleStringProperty(
            NhanKhauService.formatTrangThaiNhanKhau(c.getValue().getTrangThai())
        ));

        tblNhanKhau.setItems(residentList);
        tblNhanKhau.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                populateForm(newVal);
            }
        });
    }

    private void loadHoKhauList() {
        List<HoKhau> list = hoKhauService.getAllHoKhau(null, "DANG_O");
        cbHoKhau.setItems(FXCollections.observableArrayList(list));
        if (!list.isEmpty()) {
            cbHoKhau.getSelectionModel().selectFirst();
        }
    }

    private void loadResidents(int hoKhauId) {
        List<NhanKhau> list = nhanKhauService.getNhanKhauByHo(hoKhauId);
        residentList.setAll(list);

        List<NhanKhau> candidates = list.stream()
                .filter(nk -> !nk.isChuHo())
                .collect(Collectors.toList());
        cbChuHoMoi.setItems(FXCollections.observableArrayList(candidates));
        if (!candidates.isEmpty()) {
            cbChuHoMoi.getSelectionModel().selectFirst();
        }
    }

    @FXML
    public void onNewNhanKhau() {
        selectedNhanKhau = null;
        tblNhanKhau.getSelectionModel().clearSelection();
        lblFormTitle.setText("Thêm Nhân khẩu vào hộ");
        txtHoTen.clear();
        dpNgaySinh.setValue(LocalDate.of(1995, 1, 1));
        cbGioiTinh.getSelectionModel().select("NAM");
        txtCccd.clear();
        cbQuanHe.getEditor().setText("Thành viên");
        cbQuanHe.setValue("Thành viên");
        txtNgheNghiep.clear();
        cbTrangThai.getSelectionModel().select("THUONG_TRU");
        btnSave.setText("Thêm nhân khẩu");
        btnDelete.setDisable(true);
    }

    @FXML
    public void onSave() {
        if (!hasPermission()) return;
        HoKhau selectedHo = cbHoKhau.getValue();
        if (selectedHo == null) {
            showAlert(Alert.AlertType.WARNING, "Chưa chọn hộ", "Vui lòng chọn một hộ gia đình.");
            return;
        }
        if (!validateNhanKhauForm()) return;

        try {
            String hoTen = txtHoTen.getText().trim();
            LocalDate ngaySinh = dpNgaySinh.getValue();
            String gioiTinh = cbGioiTinh.getValue();
            String cccd = txtCccd.getText() != null ? txtCccd.getText().trim() : "";
            String quanHe = cbQuanHe.getEditor().getText().trim();
            String ngheNghiep = txtNgheNghiep.getText() != null ? txtNgheNghiep.getText().trim() : "";
            String trangThai = cbTrangThai.getValue();

            if (selectedNhanKhau == null) {
                NhanKhau nk = new NhanKhau();
                nk.setHoKhauId(selectedHo.getId());
                nk.setHoTen(hoTen);
                nk.setNgaySinh(ngaySinh);
                nk.setGioiTinh(gioiTinh);
                nk.setCccd(cccd.isEmpty() ? null : cccd);
                nk.setQuanHeChuHo(quanHe);
                nk.setNgheNghiep(ngheNghiep.isEmpty() ? null : ngheNghiep);
                nk.setTrangThai(trangThai);
                nhanKhauService.createNhanKhau(nk);
                showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã thêm nhân khẩu " + hoTen + ".");
            } else {
                // Tạo object mới thay vì sửa trực tiếp item đang hiển thị trên TableView
                NhanKhau updated = new NhanKhau();
                updated.setId(selectedNhanKhau.getId());
                updated.setHoKhauId(selectedNhanKhau.getHoKhauId());
                updated.setHoTen(hoTen);
                updated.setNgaySinh(ngaySinh);
                updated.setGioiTinh(gioiTinh);
                updated.setCccd(cccd.isEmpty() ? null : cccd);
                updated.setQuanHeChuHo(quanHe);
                updated.setNgheNghiep(ngheNghiep.isEmpty() ? null : ngheNghiep);
                updated.setTrangThai(trangThai);
                nhanKhauService.updateNhanKhau(updated);
                showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã cập nhật nhân khẩu " + hoTen + ".");
            }
            refreshCurrentHousehold(selectedHo.getId());
            onNewNhanKhau();
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi lưu Nhân khẩu", e.getMessage());
        }
    }

    @FXML
    public void onDelete() {
        if (!hasPermission() || selectedNhanKhau == null) return;
        HoKhau selectedHo = cbHoKhau.getValue();
        if (selectedHo == null) return;

        Integer newChuHoId = null;
        if (selectedNhanKhau.isChuHo()) {
            List<NhanKhau> others = residentList.stream()
                    .filter(nk -> nk.getId() != selectedNhanKhau.getId())
                    .collect(Collectors.toList());
            if (!others.isEmpty()) {
                Dialog<NhanKhau> dialog = new Dialog<>();
                dialog.setTitle("Chỉ định Chủ hộ mới");
                dialog.setHeaderText("Bạn đang xóa Chủ hộ hiện tại (" + selectedNhanKhau.getHoTen() + ").");
                dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

                ComboBox<NhanKhau> cbPick = new ComboBox<>(FXCollections.observableArrayList(others));
                cbPick.setMaxWidth(Double.MAX_VALUE);
                cbPick.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(NhanKhau nk) {
                        if (nk == null) return "";
                        String cccdLabel = nk.getCccd() != null ? " — CCCD " + nk.getCccd() : "";
                        return nk.getHoTen() + " (" + nk.getQuanHeChuHo() + cccdLabel + ")";
                    }

                    @Override
                    public NhanKhau fromString(String s) {
                        return null;
                    }
                });
                cbPick.getSelectionModel().selectFirst();

                VBox box = new VBox(8, new Label("Chọn thành viên làm Chủ hộ mới:"), cbPick);
                dialog.getDialogPane().setContent(box);
                dialog.setResultConverter(btn -> btn == ButtonType.OK ? cbPick.getValue() : null);

                Optional<NhanKhau> picked = dialog.showAndWait();
                if (picked.isEmpty()) {
                    return;
                }
                newChuHoId = picked.get().getId();
            }
        } else {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Xác nhận xóa / ngừng cư trú nhân khẩu " + selectedNhanKhau.getHoTen() + "?",
                ButtonType.OK, ButtonType.CANCEL);
            if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
                return;
            }
        }

        try {
            nhanKhauService.deleteNhanKhau(selectedNhanKhau.getId(), newChuHoId, "Xóa nhân khẩu tại màn hình UC05");
            showAlert(Alert.AlertType.INFORMATION, "Thành công", "Đã xóa / cập nhật trạng thái nhân khẩu.");
            refreshCurrentHousehold(selectedHo.getId());
            onNewNhanKhau();
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi xóa Nhân khẩu", e.getMessage());
        }
    }

    @FXML
    public void onToggleDoiChuHo() {
        boolean show = !paneDoiChuHo.isVisible();
        paneDoiChuHo.setVisible(show);
        paneDoiChuHo.setManaged(show);
    }

    @FXML
    public void onConfirmDoiChuHo() {
        if (!hasPermission()) return;
        HoKhau selectedHo = cbHoKhau.getValue();
        NhanKhau newChuHo = cbChuHoMoi.getValue();
        if (selectedHo == null || newChuHo == null) {
            showAlert(Alert.AlertType.WARNING, "Thiếu thông tin", "Vui lòng chọn thành viên làm Chủ hộ mới.");
            return;
        }
        try {
            nhanKhauService.changeChuHo(selectedHo.getId(), newChuHo.getId(), cbQuanHeMoiChoChuHoCu.getValue());
            showAlert(Alert.AlertType.INFORMATION, "Thành công",
                "Đã đổi Chủ hộ sang " + newChuHo.getHoTen() + " và đồng bộ tên chủ hộ.");
            paneDoiChuHo.setVisible(false);
            paneDoiChuHo.setManaged(false);
            refreshCurrentHousehold(selectedHo.getId());
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi đổi Chủ hộ", e.getMessage());
        }
    }

    @FXML
    public void onCancelDoiChuHo() {
        paneDoiChuHo.setVisible(false);
        paneDoiChuHo.setManaged(false);
    }

    private boolean validateNhanKhauForm() {
        String hoTen = txtHoTen.getText() != null ? txtHoTen.getText().trim() : "";
        LocalDate ngaySinh = dpNgaySinh.getValue();
        String cccd = txtCccd.getText() != null ? txtCccd.getText().trim() : "";
        String quanHe = cbQuanHe.getEditor().getText() != null ? cbQuanHe.getEditor().getText().trim() : "";

        if (hoTen.length() < 2 || ngaySinh == null || quanHe.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Thiếu thông tin", "Vui lòng nhập Họ tên (≥ 2 ký tự), Ngày sinh và Quan hệ với chủ hộ.");
            return false;
        }
        if (ngaySinh.isAfter(LocalDate.now())) {
            showAlert(Alert.AlertType.WARNING, "Ngày sinh không hợp lệ", "Ngày sinh không được lớn hơn ngày hiện tại.");
            return false;
        }
        if (!cccd.isEmpty() && !cccd.matches("\\d{12}")) {
            showAlert(Alert.AlertType.WARNING, "Sai định dạng CCCD", "Số CCCD phải gồm đúng 12 chữ số (hoặc để trống với trẻ nhỏ).");
            return false;
        }
        return true;
    }

    private void refreshCurrentHousehold(int hoKhauId) {
        loadHoKhauList();
        for (HoKhau hk : cbHoKhau.getItems()) {
            if (hk.getId() == hoKhauId) {
                cbHoKhau.getSelectionModel().select(hk);
                break;
            }
        }
        loadResidents(hoKhauId);
    }

    private void populateForm(NhanKhau nk) {
        selectedNhanKhau = nk;
        lblFormTitle.setText("Cập nhật thông tin Nhân khẩu");
        txtHoTen.setText(nk.getHoTen());
        dpNgaySinh.setValue(nk.getNgaySinh());
        cbGioiTinh.setValue(nk.getGioiTinh());
        txtCccd.setText(nk.getCccd() != null ? nk.getCccd() : "");
        cbQuanHe.getEditor().setText(nk.getQuanHeChuHo());
        cbQuanHe.setValue(nk.getQuanHeChuHo());
        txtNgheNghiep.setText(nk.getNgheNghiep() != null ? nk.getNgheNghiep() : "");
        cbTrangThai.setValue(nk.getTrangThai());
        btnSave.setText("Lưu cập nhật");
        btnDelete.setDisable(false);
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
