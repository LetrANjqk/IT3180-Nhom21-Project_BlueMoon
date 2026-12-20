package controllers;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import models.BienDongNhanKhau;
import models.HoKhau;
import models.NhanKhau;
import services.HoKhauService;
import services.NhanKhauService;
import services.NhanKhauService.BaoCaoNhanKhauRow;
import services.NhanKhauService.BaoCaoNhanKhauSummary;
import services.NhanKhauService.BienDongView;
import utils.SessionManager;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Controller dùng chung cho:
 * - NhanKhauView.fxml (UC05: Quản lý nhân khẩu trong hộ & Đổi chủ hộ)
 * - BaoCaoNhanKhauView.fxml (UC06: Biến động nhân khẩu & UC07: Báo cáo nhân khẩu / Xuất Excel)
 * - BienDongDialog.fxml (hộp thoại modal UC06 bọc ScrollPane + sizeToScene cho màn 1280x720)
 */
public class NhanKhauController {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // --- FXML UC05 (NhanKhauView.fxml) ---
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

    // --- FXML UC06 & UC07 (BaoCaoNhanKhauView.fxml) ---
    @FXML private Label lblBadgeTamVang;
    @FXML private Label lblBadgeTamTru;
    @FXML private Label lblBadgeChuyenDen;
    @FXML private Label lblBadgeChuyenDi;
    @FXML private Button btnOpenBienDongDialog;
    @FXML private Button btnRefreshBienDong;

    @FXML private ComboBox<String> cbLoaiBaoCao;
    @FXML private DatePicker dpBaoCaoTuNgay;
    @FXML private DatePicker dpBaoCaoDenNgay;
    @FXML private Button btnXemTruocBaoCao;
    @FXML private Button btnExportBaoCaoExcel;

    @FXML private Label lblKpiThuongTru;
    @FXML private Label lblKpiTamTru;
    @FXML private Label lblKpiTamVang;
    @FXML private Label lblKpiKhongCuTru;

    @FXML private TabPane tabPaneBienDongBaoCao;
    @FXML private Tab tabLichSuBienDong;
    @FXML private Tab tabBaoCaoNhanKhau;

    @FXML private TableView<BienDongView> tblBienDong;
    @FXML private TableColumn<BienDongView, String> colBdLoai;
    @FXML private TableColumn<BienDongView, String> colBdNhanKhau;
    @FXML private TableColumn<BienDongView, String> colBdCanHo;
    @FXML private TableColumn<BienDongView, String> colBdTuNgay;
    @FXML private TableColumn<BienDongView, String> colBdDenNgay;
    @FXML private TableColumn<BienDongView, String> colBdNoiDenDi;
    @FXML private TableColumn<BienDongView, String> colBdLyDo;
    @FXML private Label lblFooterBienDong;

    @FXML private Label lblBaoCaoTitle;
    @FXML private TableView<BaoCaoNhanKhauRow> tblBaoCaoNhanKhau;
    @FXML private TableColumn<BaoCaoNhanKhauRow, String> colBcCanHo;
    @FXML private TableColumn<BaoCaoNhanKhauRow, String> colBcHoTen;
    @FXML private TableColumn<BaoCaoNhanKhauRow, String> colBcNgaySinh;
    @FXML private TableColumn<BaoCaoNhanKhauRow, String> colBcGioiTinh;
    @FXML private TableColumn<BaoCaoNhanKhauRow, String> colBcCccd;
    @FXML private TableColumn<BaoCaoNhanKhauRow, String> colBcQuanHe;
    @FXML private TableColumn<BaoCaoNhanKhauRow, String> colBcTrangThai;
    @FXML private Label lblFooterBaoCao;

    private final HoKhauService hoKhauService = new HoKhauService();
    private final NhanKhauService nhanKhauService = new NhanKhauService();

    private final ObservableList<NhanKhau> residentList = FXCollections.observableArrayList();
    private final ObservableList<BienDongView> bienDongList = FXCollections.observableArrayList();
    private final ObservableList<BaoCaoNhanKhauRow> baoCaoList = FXCollections.observableArrayList();
    private NhanKhau selectedNhanKhau = null;

    @FXML
    public void initialize() {
        if (!hasPermission()) {
            showAlert(Alert.AlertType.ERROR, "Không có quyền",
                    "Chức năng Nhân khẩu, Biến động & Báo cáo chỉ dành cho Trưởng BQT và Thành viên BQT.");
            return;
        }

        if (tblNhanKhau != null) {
            initNhanKhauView();
        }
        if (tblBienDong != null || tblBaoCaoNhanKhau != null) {
            initBienDongBaoCaoView();
        }
    }

    private boolean hasPermission() {
        return SessionManager.hasRole("TRUONG_BQT") || SessionManager.hasRole("THANH_VIEN_BQT");
    }

    // =========================================================================
    // UC05: Khởi tạo & Xử lý màn hình NhanKhauView.fxml
    // =========================================================================

    private void initNhanKhauView() {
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

    private void setupHoKhauCombo() {
        cbHoKhau.setConverter(new StringConverter<>() {
            @Override
            public String toString(HoKhau hk) {
                if (hk == null) return "";
                return hk.getMaCanHo() + " — " + hk.getTenChuHo()
                        + " (" + hk.getDienTich() + " m² • " + hk.getSoNhanKhau() + " nhân khẩu)";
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

    // =========================================================================
    // UC06 & UC07: Khởi tạo & Xử lý màn hình BaoCaoNhanKhauView.fxml
    // =========================================================================

    private void initBienDongBaoCaoView() {
        if (cbLoaiBaoCao != null) {
            cbLoaiBaoCao.setItems(FXCollections.observableArrayList(
                    "ALL", "DANG_CU_TRU", "THUONG_TRU", "TAM_TRU", "TAM_VANG", "KHONG_CON_CU_TRU"
            ));
            cbLoaiBaoCao.setConverter(new StringConverter<>() {
                @Override
                public String toString(String code) {
                    if (code == null) return "";
                    switch (code) {
                        case "ALL": return "Tất cả nhân khẩu";
                        case "DANG_CU_TRU": return "Đang cư trú (trừ Không còn cư trú)";
                        default: return NhanKhauService.formatTrangThaiNhanKhau(code);
                    }
                }

                @Override
                public String fromString(String s) {
                    return null;
                }
            });
            cbLoaiBaoCao.getSelectionModel().select("DANG_CU_TRU");
        }

        if (tblBienDong != null) {
            colBdLoai.setCellValueFactory(c -> new SimpleStringProperty(
                    NhanKhauService.formatLoaiBienDong(c.getValue().getLoaiBienDong())
            ));
            colBdNhanKhau.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getHoTen()));
            colBdCanHo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMaCanHo()));
            colBdTuNgay.setCellValueFactory(c -> new SimpleStringProperty(
                    c.getValue().getTuNgay() != null ? c.getValue().getTuNgay().format(DATE_FMT) : ""
            ));
            colBdDenNgay.setCellValueFactory(c -> new SimpleStringProperty(
                    c.getValue().getDenNgay() != null ? c.getValue().getDenNgay().format(DATE_FMT) : ""
            ));
            colBdNoiDenDi.setCellValueFactory(c -> new SimpleStringProperty(
                    c.getValue().getNoiDenDi() != null ? c.getValue().getNoiDenDi() : ""
            ));
            colBdLyDo.setCellValueFactory(c -> new SimpleStringProperty(
                    c.getValue().getLyDo() != null ? c.getValue().getLyDo() : ""
            ));
            tblBienDong.setItems(bienDongList);
        }

        if (tblBaoCaoNhanKhau != null) {
            colBcCanHo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMaCanHo()));
            colBcHoTen.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getHoTen()));
            colBcNgaySinh.setCellValueFactory(c -> new SimpleStringProperty(
                    c.getValue().getNgaySinh() != null ? c.getValue().getNgaySinh().format(DATE_FMT) : ""
            ));
            colBcGioiTinh.setCellValueFactory(c -> new SimpleStringProperty(
                    "NAM".equals(c.getValue().getGioiTinh()) ? "Nam" : "Nữ"
            ));
            colBcCccd.setCellValueFactory(c -> new SimpleStringProperty(
                    c.getValue().getCccd() != null ? c.getValue().getCccd() : "(Trẻ nhỏ)"
            ));
            colBcQuanHe.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getQuanHeChuHo()));
            colBcTrangThai.setCellValueFactory(c -> new SimpleStringProperty(
                    NhanKhauService.formatTrangThaiNhanKhau(c.getValue().getTrangThai())
            ));
            tblBaoCaoNhanKhau.setItems(baoCaoList);
        }

        loadBienDongHistory();
        loadBaoCaoPreview();
    }

    @FXML
    public void onRefreshBienDong() {
        if (!hasPermission()) return;
        loadBienDongHistory();
        loadBaoCaoPreview();
    }

    @FXML
    public void onXemTruocBaoCao() {
        if (!hasPermission()) return;
        if (!validateBaoCaoDateRange()) return;
        loadBienDongHistory();
        loadBaoCaoPreview();
        if (tabPaneBienDongBaoCao != null && tabBaoCaoNhanKhau != null) {
            tabPaneBienDongBaoCao.getSelectionModel().select(tabBaoCaoNhanKhau);
        }
    }

    @FXML
    public void onExportBaoCaoExcel() {
        if (!hasPermission()) return;
        if (!validateBaoCaoDateRange()) return;

        String filter = (cbLoaiBaoCao != null && cbLoaiBaoCao.getValue() != null)
                ? cbLoaiBaoCao.getValue() : "DANG_CU_TRU";
        LocalDate tuNgay = (dpBaoCaoTuNgay != null) ? dpBaoCaoTuNgay.getValue() : null;
        LocalDate denNgay = (dpBaoCaoDenNgay != null) ? dpBaoCaoDenNgay.getValue() : null;

        BaoCaoNhanKhauSummary preview = nhanKhauService.getBaoCaoNhanKhau(filter, tuNgay, denNgay);
        if (preview.getDanhSachChiTiet().isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Không có dữ liệu",
                    "Danh sách báo cáo đang rỗng theo bộ lọc hiện tại. Vui lòng đổi bộ lọc trước khi xuất Excel.");
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Lưu Báo cáo Nhân khẩu (.xlsx)");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel Workbook (*.xlsx)", "*.xlsx"));
        chooser.setInitialFileName("BaoCao_NhanKhau_" + filter + "_" + LocalDate.now() + ".xlsx");

        Stage owner = (btnExportBaoCaoExcel != null && btnExportBaoCaoExcel.getScene() != null)
                ? (Stage) btnExportBaoCaoExcel.getScene().getWindow() : null;
        File output = chooser.showSaveDialog(owner);
        if (output == null) {
            return;
        }
        if (!output.getName().toLowerCase().endsWith(".xlsx")) {
            output = new File(output.getParentFile(), output.getName() + ".xlsx");
        }

        try {
            boolean ok = nhanKhauService.exportBaoCaoNhanKhau(filter, tuNgay, denNgay, output);
            if (ok) {
                showAlert(Alert.AlertType.INFORMATION, "Xuất Excel thành công",
                        "Đã xuất báo cáo nhân khẩu tới:\n" + output.getAbsolutePath());
            } else {
                showAlert(Alert.AlertType.ERROR, "Xuất Excel thất bại",
                        "Không thể ghi tệp Excel. Vui lòng kiểm tra tệp có đang mở bằng ứng dụng khác không.");
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi xuất Excel", e.getMessage());
        }
    }

    @FXML
    @SuppressWarnings("unchecked")
    public void onOpenBienDongDialog() {
        if (!hasPermission()) return;
        URL url = getClass().getResource("/views/nhankhau/BienDongDialog.fxml");
        if (url == null) {
            showAlert(Alert.AlertType.ERROR, "Thiếu giao diện", "Không tìm thấy /views/nhankhau/BienDongDialog.fxml");
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(url);
            Parent dialogContent = loader.load();
            Map<String, Object> ns = loader.getNamespace();

            ComboBox<String> cbLoai = (ComboBox<String>) ns.get("cbLoaiBienDong");
            ComboBox<HoKhau> cbHo = (ComboBox<HoKhau>) ns.get("cbHoKhauBienDong");
            VBox vboxHienCo = (VBox) ns.get("vboxNhanKhauHienCo");
            ComboBox<NhanKhau> cbNk = (ComboBox<NhanKhau>) ns.get("cbNhanKhauBienDong");
            DatePicker dpTu = (DatePicker) ns.get("dpTuNgay");
            DatePicker dpDen = (DatePicker) ns.get("dpDenNgay");

            VBox vboxNkMoi = (VBox) ns.get("vboxNhanKhauMoi");
            TextField txtTenMoi = (TextField) ns.get("txtHoTenMoi");
            DatePicker dpNsMoi = (DatePicker) ns.get("dpNgaySinhMoi");
            ComboBox<String> cbGtMoi = (ComboBox<String>) ns.get("cbGioiTinhMoi");
            TextField txtCccdMoi = (TextField) ns.get("txtCccdMoi");
            ComboBox<String> cbQhMoi = (ComboBox<String>) ns.get("cbQuanHeMoi");
            TextField txtNnMoi = (TextField) ns.get("txtNgheNghiepMoi");

            VBox vboxChuHoMoi = (VBox) ns.get("vboxChuHoThayThe");
            ComboBox<NhanKhau> cbChuHoThay = (ComboBox<NhanKhau>) ns.get("cbChuHoThayThe");

            TextField txtNoiDenDi = (TextField) ns.get("txtNoiDenDi");
            TextArea txtGhiChu = (TextArea) ns.get("txtGhiChu");
            Label lblErr = (Label) ns.get("lblFormError");
            Button btnCancel = (Button) ns.get("btnCancelBienDong");
            Button btnConfirm = (Button) ns.get("btnConfirmBienDong");

            // Bọc ScrollPane để không bị khuất nút Xác nhận trên màn 1280x720
            ScrollPane scrollPane = new ScrollPane(dialogContent);
            scrollPane.setFitToWidth(true);
            scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            scrollPane.setPrefWidth(620);
            scrollPane.setMaxHeight(640);
            scrollPane.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

            Stage dialogStage = new Stage();
            dialogStage.setTitle("Ghi nhận Biến động Nhân khẩu (UC06)");
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            dialogStage.setMinWidth(620);
            if (btnOpenBienDongDialog != null && btnOpenBienDongDialog.getScene() != null) {
                dialogStage.initOwner(btnOpenBienDongDialog.getScene().getWindow());
            }
            dialogStage.setScene(new Scene(scrollPane));
            dialogStage.setResizable(true);

            // Thiết lập dữ liệu ComboBox
            cbLoai.setItems(FXCollections.observableArrayList(
                    "SINH_MOI", "CHUYEN_DEN", "TAM_TRU_MOI", "TAM_TRU", "TAM_VANG", "CHUYEN_DI", "QUA_DOI"
            ));
            cbLoai.setConverter(new StringConverter<>() {
                @Override
                public String toString(String code) {
                    if ("TAM_TRU_MOI".equals(code)) return "Tạm trú (Người mới)";
                    if ("TAM_TRU".equals(code)) return "Tạm trú (Nhân khẩu đã có)";
                    return NhanKhauService.formatLoaiBienDong(code);
                }

                @Override
                public String fromString(String s) {
                    return null;
                }
            });
            cbLoai.getSelectionModel().select("TAM_VANG");

            cbHo.setItems(FXCollections.observableArrayList(hoKhauService.getAllHoKhau(null, "DANG_O")));
            cbHo.setConverter(new StringConverter<>() {
                @Override
                public String toString(HoKhau hk) {
                    return hk == null ? "" : hk.getMaCanHo() + " — " + hk.getTenChuHo();
                }

                @Override
                public HoKhau fromString(String s) {
                    return null;
                }
            });

            StringConverter<NhanKhau> nkConverter = new StringConverter<>() {
                @Override
                public String toString(NhanKhau nk) {
                    if (nk == null) return "";
                    String cccd = nk.getCccd() != null ? " — CCCD " + nk.getCccd() : "";
                    return nk.getHoTen() + " (" + nk.getQuanHeChuHo() + cccd + ")";
                }

                @Override
                public NhanKhau fromString(String s) {
                    return null;
                }
            };
            cbNk.setConverter(nkConverter);
            cbChuHoThay.setConverter(nkConverter);

            cbGtMoi.setItems(FXCollections.observableArrayList("NAM", "NU"));
            cbGtMoi.getSelectionModel().select("NAM");
            cbQhMoi.setItems(FXCollections.observableArrayList("Con", "Vợ/Chồng", "Bố/Mẹ", "Anh/Chị/Em", "Thành viên", "Tạm trú", "Chủ hộ", "Khác"));
            cbQhMoi.getSelectionModel().select("Thành viên");
            cbQhMoi.getEditor().setText("Thành viên");
            dpTu.setValue(LocalDate.now());
            dpNsMoi.setValue(LocalDate.now());

            // Helper cập nhật ẩn/hiện khối nhập + gọi sizeToScene()
            Runnable refreshDialogSections = () -> {
                String loai = cbLoai.getValue();
                boolean isAddNewMode = "SINH_MOI".equals(loai) || "CHUYEN_DEN".equals(loai) || "TAM_TRU_MOI".equals(loai);
                boolean isLeaveMode = "CHUYEN_DI".equals(loai) || "QUA_DOI".equals(loai);

                setVisibleManaged(vboxNkMoi, isAddNewMode);
                setVisibleManaged(vboxHienCo, !isAddNewMode);

                NhanKhau picked = cbNk.getValue();
                boolean needNewHead = false;
                if (!isAddNewMode && isLeaveMode && picked != null && picked.isChuHo()) {
                    List<NhanKhau> others = cbNk.getItems().stream()
                            .filter(x -> x.getId() != picked.getId())
                            .collect(Collectors.toList());
                    cbChuHoThay.setItems(FXCollections.observableArrayList(others));
                    if (!others.isEmpty()) {
                        cbChuHoThay.getSelectionModel().selectFirst();
                        needNewHead = true;
                    }
                }
                setVisibleManaged(vboxChuHoMoi, needNewHead);
                dialogStage.sizeToScene();
            };

            cbHo.valueProperty().addListener((obs, oldV, newV) -> {
                if (newV != null) {
                    List<NhanKhau> list = nhanKhauService.getNhanKhauByHo(newV.getId());
                    cbNk.setItems(FXCollections.observableArrayList(list));
                    if (!list.isEmpty()) {
                        cbNk.getSelectionModel().selectFirst();
                    }
                } else {
                    cbNk.getItems().clear();
                }
                refreshDialogSections.run();
            });
            cbLoai.valueProperty().addListener((obs, oldV, newV) -> refreshDialogSections.run());
            cbNk.valueProperty().addListener((obs, oldV, newV) -> refreshDialogSections.run());

            if (!cbHo.getItems().isEmpty()) {
                cbHo.getSelectionModel().selectFirst();
            } else {
                refreshDialogSections.run();
            }

            btnCancel.setOnAction(e -> dialogStage.close());
            btnConfirm.setOnAction(e -> {
                setVisibleManaged(lblErr, false);
                try {
                    String loai = cbLoai.getValue();
                    HoKhau ho = cbHo.getValue();
                    if (ho == null) {
                        throw new IllegalArgumentException("Vui lòng chọn hộ gia đình.");
                    }
                    LocalDate tuNgay = dpTu.getValue();
                    LocalDate denNgay = dpDen.getValue();

                    BienDongNhanKhau bd = new BienDongNhanKhau();
                    bd.setHoKhauId(ho.getId());
                    bd.setLoaiBienDong(loai);
                    bd.setTuNgay(tuNgay);
                    bd.setDenNgay(denNgay);
                    bd.setNoiDenDi(txtNoiDenDi.getText());
                    bd.setLyDo(txtGhiChu.getText());

                    if ("SINH_MOI".equals(loai) || "CHUYEN_DEN".equals(loai) || "TAM_TRU_MOI".equals(loai)) {
                        String effectiveLoai = "TAM_TRU_MOI".equals(loai) ? "TAM_TRU" : loai;
                        bd.setLoaiBienDong(effectiveLoai);

                        String qhEditor = cbQhMoi.getEditor().getText();
                        String quanHe = (qhEditor != null && !qhEditor.isBlank()) ? qhEditor.trim() : cbQhMoi.getValue();

                        NhanKhau nkMoi = new NhanKhau();
                        nkMoi.setHoKhauId(ho.getId());
                        nkMoi.setHoTen(txtTenMoi.getText());
                        nkMoi.setNgaySinh(dpNsMoi.getValue());
                        nkMoi.setGioiTinh(cbGtMoi.getValue());
                        String cccd = txtCccdMoi.getText() != null ? txtCccdMoi.getText().trim() : "";
                        nkMoi.setCccd(cccd.isEmpty() ? null : cccd);
                        nkMoi.setQuanHeChuHo(quanHe);
                        nkMoi.setNgheNghiep(txtNnMoi.getText());
                        nhanKhauService.recordBienDongNhanKhauMoi(nkMoi, bd);
                    } else {
                        NhanKhau nk = cbNk.getValue();
                        if (nk == null) {
                            throw new IllegalArgumentException("Vui lòng chọn nhân khẩu liên quan.");
                        }
                        bd.setNhanKhauId(nk.getId());
                        Integer newHeadId = null;
                        if (vboxChuHoMoi.isVisible() && cbChuHoThay.getValue() != null) {
                            newHeadId = cbChuHoThay.getValue().getId();
                        }
                        nhanKhauService.recordBienDong(bd, newHeadId, "Khác");
                    }

                    dialogStage.close();
                    loadBienDongHistory();
                    loadBaoCaoPreview();
                    showAlert(Alert.AlertType.INFORMATION, "Thành công",
                            "Đã ghi nhận biến động " + NhanKhauService.formatLoaiBienDong(loai) + " và đồng bộ trạng thái.");
                } catch (Exception ex) {
                    lblErr.setText(ex.getMessage());
                    setVisibleManaged(lblErr, true);
                    dialogStage.sizeToScene();
                }
            });

            dialogStage.showAndWait();
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi mở hộp thoại", "Không thể nạp BienDongDialog.fxml: " + e.getMessage());
        }
    }

    private void loadBienDongHistory() {
        if (tblBienDong == null) return;
        try {
            LocalDate tu = (dpBaoCaoTuNgay != null) ? dpBaoCaoTuNgay.getValue() : null;
            LocalDate den = (dpBaoCaoDenNgay != null) ? dpBaoCaoDenNgay.getValue() : null;
            List<BienDongView> history = nhanKhauService.getBienDongHistory(null, "ALL", tu, den);
            bienDongList.setAll(history);

            long tamVang = history.stream().filter(x -> "TAM_VANG".equals(x.getLoaiBienDong())).count();
            long tamTru = history.stream().filter(x -> "TAM_TRU".equals(x.getLoaiBienDong())).count();
            long chuyenDen = history.stream().filter(x -> "CHUYEN_DEN".equals(x.getLoaiBienDong())).count();
            long chuyenDi = history.stream().filter(x -> "CHUYEN_DI".equals(x.getLoaiBienDong())).count();

            if (lblBadgeTamVang != null) lblBadgeTamVang.setText(tamVang + " Tạm vắng");
            if (lblBadgeTamTru != null) lblBadgeTamTru.setText(tamTru + " Tạm trú");
            if (lblBadgeChuyenDen != null) lblBadgeChuyenDen.setText(chuyenDen + " Chuyển đến");
            if (lblBadgeChuyenDi != null) lblBadgeChuyenDi.setText(chuyenDi + " Chuyển đi");
            if (lblFooterBienDong != null) lblFooterBienDong.setText("Tổng: " + history.size() + " bản ghi biến động");
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi tải lịch sử biến động", e.getMessage());
        }
    }

    private void loadBaoCaoPreview() {
        try {
            String filter = (cbLoaiBaoCao != null && cbLoaiBaoCao.getValue() != null)
                    ? cbLoaiBaoCao.getValue() : "DANG_CU_TRU";
            LocalDate tu = (dpBaoCaoTuNgay != null) ? dpBaoCaoTuNgay.getValue() : null;
            LocalDate den = (dpBaoCaoDenNgay != null) ? dpBaoCaoDenNgay.getValue() : null;
            BaoCaoNhanKhauSummary summary = nhanKhauService.getBaoCaoNhanKhau(filter, tu, den);
            if (tblBaoCaoNhanKhau != null) {
                baoCaoList.setAll(summary.getDanhSachChiTiet());
            }
            if (lblKpiThuongTru != null) lblKpiThuongTru.setText(summary.getTongThuongTru() + " người");
            if (lblKpiTamTru != null) lblKpiTamTru.setText(summary.getTongTamTru() + " người");
            if (lblKpiTamVang != null) lblKpiTamVang.setText(summary.getTongTamVang() + " người");
            if (lblKpiKhongCuTru != null) lblKpiKhongCuTru.setText(summary.getTongKhongConCuTru() + " người");
            if (lblBaoCaoTitle != null) {
                String label = "ALL".equals(filter) ? "Tất cả nhân khẩu"
                        : ("DANG_CU_TRU".equals(filter) ? "Đang cư trú" : NhanKhauService.formatTrangThaiNhanKhau(filter));
                lblBaoCaoTitle.setText("Xem trước báo cáo: " + label + " (" + summary.getDanhSachChiTiet().size() + " người)");
            }
            if (lblFooterBaoCao != null) {
                lblFooterBaoCao.setText("Tổng: " + summary.getDanhSachChiTiet().size() + " nhân khẩu • "
                        + summary.getTongHoDangO() + " hộ đang ở");
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi tải báo cáo nhân khẩu", e.getMessage());
        }
    }

    private boolean validateBaoCaoDateRange() {
        LocalDate tu = (dpBaoCaoTuNgay != null) ? dpBaoCaoTuNgay.getValue() : null;
        LocalDate den = (dpBaoCaoDenNgay != null) ? dpBaoCaoDenNgay.getValue() : null;
        if (tu != null && den != null && den.isBefore(tu)) {
            showAlert(Alert.AlertType.WARNING, "Khoảng ngày không hợp lệ", "Đến ngày phải lớn hơn hoặc bằng Từ ngày.");
            return false;
        }
        return true;
    }

    private void setVisibleManaged(Node node, boolean visible) {
        if (node != null) {
            node.setVisible(visible);
            node.setManaged(visible);
        }
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
