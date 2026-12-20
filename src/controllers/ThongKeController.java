package controllers;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import models.KhoanThu;
import models.KyThu;
import models.ThongKeDong;
import services.AuthService;
import services.ThongKeService;
import services.ThongKeService.BienLaiTraCuuRow;
import services.ThongKeService.HoKhauTraCuuRow;
import services.ThongKeService.NhanKhauTraCuuRow;
import services.ThongKeService.ThongKeTongHop;
import utils.SessionManager;

import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ThongKeController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final ThongKeService thongKeService = new ThongKeService();

    // =========================================================================
    // FXML UC13 (TraCuuView.fxml)
    // =========================================================================
    @FXML private Label lblQueryTime;
    @FXML private TabPane tabPaneTraCuu;

    // Tab 1: Hộ gia đình
    @FXML private Tab tabHoGiaDinh;
    @FXML private TextField txtKeywordHoKhau;
    @FXML private ComboBox<KyThu> cbKyThuHoKhau;
    @FXML private ComboBox<KhoanThu> cbKhoanThuHoKhau;
    @FXML private ComboBox<String> cbTrangThaiHoKhau;
    @FXML private Button btnSearchHoKhau;
    @FXML private Button btnResetHoKhau;
    @FXML private Label lblResultHoKhauTitle;
    @FXML private Button btnExportHoKhauExcel;
    @FXML private TableView<HoKhauTraCuuRow> tblTraCuuHoKhau;
    @FXML private TableColumn<HoKhauTraCuuRow, String> colTcMaCanHo;
    @FXML private TableColumn<HoKhauTraCuuRow, String> colTcChuHo;
    @FXML private TableColumn<HoKhauTraCuuRow, String> colTcDienTich;
    @FXML private TableColumn<HoKhauTraCuuRow, String> colTcSdt;
    @FXML private TableColumn<HoKhauTraCuuRow, String> colTcSoNhanKhau;
    @FXML private TableColumn<HoKhauTraCuuRow, String> colTcTinhTrangPhi;
    @FXML private TableColumn<HoKhauTraCuuRow, String> colTcTrangThaiHo;
    @FXML private Label lblFooterHoKhau;

    // Tab 2: Nhân khẩu
    @FXML private Tab tabNhanKhau;
    @FXML private TextField txtKeywordNhanKhau;
    @FXML private ComboBox<String> cbTrangThaiNhanKhau;
    @FXML private ComboBox<String> cbGioiTinhNhanKhau;
    @FXML private Button btnSearchNhanKhau;
    @FXML private Button btnResetNhanKhau;
    @FXML private Label lblResultNhanKhauTitle;
    @FXML private Button btnExportNhanKhauExcel;
    @FXML private TableView<NhanKhauTraCuuRow> tblTraCuuNhanKhau;
    @FXML private TableColumn<NhanKhauTraCuuRow, String> colNkCanHo;
    @FXML private TableColumn<NhanKhauTraCuuRow, String> colNkHoTen;
    @FXML private TableColumn<NhanKhauTraCuuRow, String> colNkNgaySinh;
    @FXML private TableColumn<NhanKhauTraCuuRow, String> colNkGioiTinh;
    @FXML private TableColumn<NhanKhauTraCuuRow, String> colNkCccd;
    @FXML private TableColumn<NhanKhauTraCuuRow, String> colNkQuanHe;
    @FXML private TableColumn<NhanKhauTraCuuRow, String> colNkTrangThai;
    @FXML private Label lblFooterNhanKhau;

    // Tab 3: Phiếu thu / Biên lai
    @FXML private Tab tabPhieuThu;
    @FXML private TextField txtKeywordBienLai;
    @FXML private ComboBox<KyThu> cbKyThuBienLai;
    @FXML private ComboBox<KhoanThu> cbKhoanThuBienLai;
    @FXML private ComboBox<String> cbTrangThaiBienLai;
    @FXML private Button btnSearchBienLai;
    @FXML private Button btnResetBienLai;
    @FXML private Label lblResultBienLaiTitle;
    @FXML private Button btnExportBienLaiExcel;
    @FXML private TableView<BienLaiTraCuuRow> tblTraCuuBienLai;
    @FXML private TableColumn<BienLaiTraCuuRow, String> colBlMaBienLai;
    @FXML private TableColumn<BienLaiTraCuuRow, String> colBlCanHo;
    @FXML private TableColumn<BienLaiTraCuuRow, String> colBlNguoiNop;
    @FXML private TableColumn<BienLaiTraCuuRow, String> colBlKhoanThu;
    @FXML private TableColumn<BienLaiTraCuuRow, String> colBlNgayNop;
    @FXML private TableColumn<BienLaiTraCuuRow, String> colBlSoTien;
    @FXML private TableColumn<BienLaiTraCuuRow, String> colBlTrangThai;
    @FXML private Label lblFooterBienLai;

    // =========================================================================
    // FXML UC14 (ThongKeView.fxml)
    // =========================================================================
    @FXML private ComboBox<KyThu> cbKyThongKe;
    @FXML private ComboBox<String> cbLoaiKhoanThu;
    @FXML private ComboBox<KhoanThu> cbKhoanThuCuThe;
    @FXML private DatePicker dpTuNgay;
    @FXML private DatePicker dpDenNgay;
    @FXML private Button btnLocThongKe;
    @FXML private Button btnExportThongKeExcel;

    @FXML private Label lblTongPhaiThu;
    @FXML private Label lblTongPhaiThuSub;
    @FXML private Label lblTongDaThuHopLe;
    @FXML private Label lblTongDaThuSub;
    @FXML private Label lblTongConThieu;
    @FXML private Label lblTongConThieuSub;
    @FXML private Label lblTongTuNguyen;
    @FXML private Label lblTongTuNguyenSub;

    @FXML private Label lblProgressTitle;
    @FXML private Label lblTongTyLeBatBuoc;
    @FXML private VBox vboxProgressBars;

    @FXML private TableView<ThongKeDong> tblThongKe;
    @FXML private TableColumn<ThongKeDong, String> colTkKhoanThu;
    @FXML private TableColumn<ThongKeDong, String> colTkLoai;
    @FXML private TableColumn<ThongKeDong, String> colTkSoHoNop;
    @FXML private TableColumn<ThongKeDong, String> colTkPhaiThu;
    @FXML private TableColumn<ThongKeDong, String> colTkDaThu;
    @FXML private TableColumn<ThongKeDong, String> colTkConThieu;
    @FXML private TableColumn<ThongKeDong, String> colTkTyLe;
    @FXML private Label lblTongThucThuToanKy;

    private final ObservableList<HoKhauTraCuuRow> hoKhauRows = FXCollections.observableArrayList();
    private final ObservableList<NhanKhauTraCuuRow> nhanKhauRows = FXCollections.observableArrayList();
    private final ObservableList<BienLaiTraCuuRow> bienLaiRows = FXCollections.observableArrayList();
    private final ObservableList<ThongKeDong> thongKeRows = FXCollections.observableArrayList();

    private List<KyThu> allKyThu = new ArrayList<>();
    private List<KhoanThu> allKhoanThu = new ArrayList<>();
    private ThongKeTongHop lastThongKe = null;

    @FXML
    public void initialize() {
        if (SessionManager.getCurrentUser() == null) {
            return;
        }
        allKyThu = thongKeService.getAllKyThu();
        allKhoanThu = thongKeService.getAllKhoanThu();

        if (tabPaneTraCuu != null) {
            initTraCuuView();
        }
        if (tblThongKe != null) {
            initThongKeView();
        }
    }

    // =========================================================================
    // UC13: Khởi tạo & xử lý màn hình TraCuuView.fxml
    // =========================================================================

    private void initTraCuuView() {
        boolean isThuQuy = SessionManager.hasRole(AuthService.ROLE_THU_QUY);
        if (isThuQuy && tabNhanKhau != null) {
            tabPaneTraCuu.getTabs().remove(tabNhanKhau);
        }

        setupKyThuCombo(cbKyThuHoKhau, true);
        setupKhoanThuCombo(cbKhoanThuHoKhau, allKhoanThu);
        cbTrangThaiHoKhau.setItems(FXCollections.observableArrayList("ALL", "DA_NOP", "NOP_MOT_PHAN", "CHUA_NOP"));
        cbTrangThaiHoKhau.setConverter(new SimpleCodeConverter(code -> {
            switch (code) {
                case "DA_NOP": return "Đã nộp đủ";
                case "NOP_MOT_PHAN": return "Nộp một phần";
                case "CHUA_NOP": return "Chưa nộp";
                default: return "Tất cả trạng thái";
            }
        }));
        cbTrangThaiHoKhau.getSelectionModel().select("ALL");

        setupKyThuCombo(cbKyThuBienLai, true);
        setupKhoanThuCombo(cbKhoanThuBienLai, allKhoanThu);
        cbTrangThaiBienLai.setItems(FXCollections.observableArrayList("ALL", "HOP_LE", "DA_HUY"));
        cbTrangThaiBienLai.setConverter(new SimpleCodeConverter(code -> {
            switch (code) {
                case "HOP_LE": return "Hợp lệ";
                case "DA_HUY": return "Đã hủy";
                default: return "Tất cả trạng thái";
            }
        }));
        cbTrangThaiBienLai.getSelectionModel().select("ALL");

        if (!isThuQuy) {
            cbTrangThaiNhanKhau.setItems(FXCollections.observableArrayList(
                    "ALL", "THUONG_TRU", "TAM_TRU", "TAM_VANG", "KHONG_CON_CU_TRU"
            ));
            cbTrangThaiNhanKhau.setConverter(new SimpleCodeConverter(code ->
                    "ALL".equals(code) ? "Tất cả trạng thái" : ThongKeService.formatTrangThaiNhanKhau(code)));
            cbTrangThaiNhanKhau.getSelectionModel().select("ALL");

            cbGioiTinhNhanKhau.setItems(FXCollections.observableArrayList("ALL", "NAM", "NU"));
            cbGioiTinhNhanKhau.setConverter(new SimpleCodeConverter(code ->
                    "ALL".equals(code) ? "Tất cả giới tính" : ThongKeService.formatGioiTinh(code)));
            cbGioiTinhNhanKhau.getSelectionModel().select("ALL");
        }

        setupHoKhauTable();
        if (!isThuQuy) {
            setupNhanKhauTable();
        }
        setupBienLaiTable();

        onSearchHoKhau();
        if (!isThuQuy) {
            onSearchNhanKhau();
        }
        onSearchBienLai();
    }

    private void setupHoKhauTable() {
        colTcMaCanHo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMaCanHo()));
        colTcChuHo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTenChuHo()));
        colTcDienTich.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getDienTich().stripTrailingZeros().toPlainString()));
        colTcSdt.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getSoDienThoai() != null ? c.getValue().getSoDienThoai() : ""));
        colTcSoNhanKhau.setCellValueFactory(c -> new SimpleStringProperty(
                String.valueOf(c.getValue().getSoNhanKhau())));
        colTcTinhTrangPhi.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTinhTrangPhiLabel()));
        colTcTrangThaiHo.setCellValueFactory(c -> new SimpleStringProperty(
                ThongKeService.formatTrangThaiHo(c.getValue().getTrangThaiHo())));
        colTcTrangThaiHo.setCellFactory(col -> createBadgeCell(val ->
                "Đang ở".equals(val) ? "badge-success" : "badge-neutral"));
        tblTraCuuHoKhau.setItems(hoKhauRows);
    }

    private void setupNhanKhauTable() {
        colNkCanHo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMaCanHo()));
        colNkHoTen.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getHoTen()));
        colNkNgaySinh.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getNgaySinh() != null ? c.getValue().getNgaySinh().format(DATE_FMT) : ""));
        colNkGioiTinh.setCellValueFactory(c -> new SimpleStringProperty(
                ThongKeService.formatGioiTinh(c.getValue().getGioiTinh())));
        colNkCccd.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getCccd() != null ? c.getValue().getCccd() : "(Trẻ nhỏ)"));
        colNkQuanHe.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getQuanHeChuHo()));
        colNkTrangThai.setCellValueFactory(c -> new SimpleStringProperty(
                ThongKeService.formatTrangThaiNhanKhau(c.getValue().getTrangThai())));
        colNkTrangThai.setCellFactory(col -> createBadgeCell(val -> {
            if ("Thường trú".equals(val)) return "badge-success";
            if ("Tạm trú".equals(val)) return "badge-info";
            if ("Tạm vắng".equals(val)) return "badge-warning";
            return "badge-neutral";
        }));
        tblTraCuuNhanKhau.setItems(nhanKhauRows);
    }

    private void setupBienLaiTable() {
        colBlMaBienLai.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMaBienLai()));
        colBlCanHo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMaCanHo()));
        colBlNguoiNop.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNguoiNop()));
        colBlKhoanThu.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTenKhoanThu()));
        colBlNgayNop.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getNgayNop() != null ? c.getValue().getNgayNop().format(DATE_FMT) : ""));
        colBlSoTien.setCellValueFactory(c -> new SimpleStringProperty(
                ThongKeService.formatMoney(c.getValue().getSoTienNop())));
        colBlTrangThai.setCellValueFactory(c -> new SimpleStringProperty(
                ThongKeService.formatTrangThaiBienLai(c.getValue().getTrangThai())));
        colBlTrangThai.setCellFactory(col -> createBadgeCell(val ->
                "Hợp lệ".equals(val) ? "badge-success" : "badge-danger"));
        tblTraCuuBienLai.setItems(bienLaiRows);
    }

    @FXML
    public void onSearchHoKhau() {
        try {
            long start = System.nanoTime();
            KyThu ky = cbKyThuHoKhau.getValue();
            KhoanThu kt = cbKhoanThuHoKhau.getValue();
            List<HoKhauTraCuuRow> list = thongKeService.searchHoKhau(
                    txtKeywordHoKhau.getText(),
                    ky != null ? ky.getId() : null,
                    kt != null ? kt.getId() : null,
                    cbTrangThaiHoKhau.getValue()
            );
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
            hoKhauRows.setAll(list);
            updateQueryTime(elapsedMs);
            if (lblResultHoKhauTitle != null) {
                lblResultHoKhauTitle.setText("Kết quả tra cứu Hộ gia đình (" + list.size() + " hộ)");
            }
            if (lblFooterHoKhau != null) {
                lblFooterHoKhau.setText("Tìm thấy " + list.size() + " hộ gia đình phù hợp");
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi tra cứu hộ gia đình", e.getMessage());
        }
    }

    @FXML
    public void onResetHoKhau() {
        txtKeywordHoKhau.clear();
        selectLatestKy(cbKyThuHoKhau);
        cbKhoanThuHoKhau.getSelectionModel().selectFirst();
        cbTrangThaiHoKhau.getSelectionModel().select("ALL");
        onSearchHoKhau();
    }

    @FXML
    public void onSearchNhanKhau() {
        if (SessionManager.hasRole(AuthService.ROLE_THU_QUY)) {
            return;
        }
        try {
            long start = System.nanoTime();
            List<NhanKhauTraCuuRow> list = thongKeService.searchNhanKhau(
                    txtKeywordNhanKhau.getText(),
                    cbTrangThaiNhanKhau.getValue(),
                    cbGioiTinhNhanKhau.getValue()
            );
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
            nhanKhauRows.setAll(list);
            updateQueryTime(elapsedMs);
            if (lblResultNhanKhauTitle != null) {
                lblResultNhanKhauTitle.setText("Kết quả tra cứu Nhân khẩu (" + list.size() + " người)");
            }
            if (lblFooterNhanKhau != null) {
                lblFooterNhanKhau.setText("Tìm thấy " + list.size() + " nhân khẩu phù hợp");
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi tra cứu nhân khẩu", e.getMessage());
        }
    }

    @FXML
    public void onResetNhanKhau() {
        if (SessionManager.hasRole(AuthService.ROLE_THU_QUY)) {
            return;
        }
        txtKeywordNhanKhau.clear();
        cbTrangThaiNhanKhau.getSelectionModel().select("ALL");
        cbGioiTinhNhanKhau.getSelectionModel().select("ALL");
        onSearchNhanKhau();
    }

    @FXML
    public void onSearchBienLai() {
        try {
            long start = System.nanoTime();
            KyThu ky = cbKyThuBienLai.getValue();
            KhoanThu kt = cbKhoanThuBienLai.getValue();
            List<BienLaiTraCuuRow> list = thongKeService.searchBienLai(
                    txtKeywordBienLai.getText(),
                    ky != null ? ky.getId() : null,
                    kt != null ? kt.getId() : null,
                    cbTrangThaiBienLai.getValue()
            );
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
            bienLaiRows.setAll(list);
            updateQueryTime(elapsedMs);
            if (lblResultBienLaiTitle != null) {
                lblResultBienLaiTitle.setText("Kết quả tra cứu Phiếu thu / Biên lai (" + list.size() + " biên lai)");
            }
            if (lblFooterBienLai != null) {
                long hopLe = list.stream().filter(r -> "HOP_LE".equalsIgnoreCase(r.getTrangThai())).count();
                lblFooterBienLai.setText("Tìm thấy " + list.size() + " biên lai (" + hopLe + " hợp lệ)");
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi tra cứu biên lai", e.getMessage());
        }
    }

    @FXML
    public void onResetBienLai() {
        txtKeywordBienLai.clear();
        selectLatestKy(cbKyThuBienLai);
        cbKhoanThuBienLai.getSelectionModel().selectFirst();
        cbTrangThaiBienLai.getSelectionModel().select("ALL");
        onSearchBienLai();
    }

    @FXML
    public void onExportTraCuuExcel() {
        if (tabPaneTraCuu == null) return;
        Tab selectedTab = tabPaneTraCuu.getSelectionModel().getSelectedItem();
        if (selectedTab == null) return;

        try {
            if (selectedTab == tabHoGiaDinh) {
                if (hoKhauRows.isEmpty()) {
                    showAlert(Alert.AlertType.WARNING, "Không có dữ liệu", "Danh sách tra cứu hộ gia đình đang rỗng.");
                    return;
                }
                File out = chooseExcelSaveFile("TraCuu_HoGiaDinh_" + LocalDate.now() + ".xlsx", btnExportHoKhauExcel);
                if (out == null) return;
                boolean ok = thongKeService.exportTraCuuHoKhau(new ArrayList<>(hoKhauRows), out);
                notifyExportResult(ok, out);
            } else if (selectedTab == tabNhanKhau) {
                if (nhanKhauRows.isEmpty()) {
                    showAlert(Alert.AlertType.WARNING, "Không có dữ liệu", "Danh sách tra cứu nhân khẩu đang rỗng.");
                    return;
                }
                File out = chooseExcelSaveFile("TraCuu_NhanKhau_" + LocalDate.now() + ".xlsx", btnExportNhanKhauExcel);
                if (out == null) return;
                boolean ok = thongKeService.exportTraCuuNhanKhau(new ArrayList<>(nhanKhauRows), out);
                notifyExportResult(ok, out);
            } else if (selectedTab == tabPhieuThu) {
                if (bienLaiRows.isEmpty()) {
                    showAlert(Alert.AlertType.WARNING, "Không có dữ liệu", "Danh sách tra cứu biên lai đang rỗng.");
                    return;
                }
                File out = chooseExcelSaveFile("TraCuu_BienLai_" + LocalDate.now() + ".xlsx", btnExportBienLaiExcel);
                if (out == null) return;
                boolean ok = thongKeService.exportTraCuuBienLai(new ArrayList<>(bienLaiRows), out);
                notifyExportResult(ok, out);
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi xuất Excel", e.getMessage());
        }
    }

    private void updateQueryTime(long ms) {
        if (lblQueryTime == null) return;
        lblQueryTime.setText("Phản hồi: " + ms + " ms (≤ 2s — NFR-005)");
        lblQueryTime.getStyleClass().removeAll("badge-success", "badge-warning", "badge-danger");
        lblQueryTime.getStyleClass().add(ms <= 2000 ? "badge-success" : "badge-danger");
    }

    // =========================================================================
    // UC14: Khởi tạo & xử lý màn hình ThongKeView.fxml
    // =========================================================================

    private void initThongKeView() {
        setupKyThuCombo(cbKyThongKe, true);

        cbLoaiKhoanThu.setItems(FXCollections.observableArrayList("ALL", "BAT_BUOC", "TU_NGUYEN"));
        cbLoaiKhoanThu.setConverter(new SimpleCodeConverter(code -> {
            switch (code) {
                case "BAT_BUOC": return "Khoản bắt buộc";
                case "TU_NGUYEN": return "Đóng góp tự nguyện";
                default: return "Tất cả loại";
            }
        }));
        cbLoaiKhoanThu.getSelectionModel().select("ALL");

        setupKhoanThuCombo(cbKhoanThuCuThe, allKhoanThu);
        cbLoaiKhoanThu.valueProperty().addListener((obs, oldV, newV) -> {
            List<KhoanThu> filtered = allKhoanThu.stream()
                    .filter(k -> "ALL".equals(newV) || newV.equalsIgnoreCase(k.getLoaiKhoanThu()))
                    .collect(Collectors.toList());
            setupKhoanThuCombo(cbKhoanThuCuThe, filtered);
        });

        colTkKhoanThu.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTenKhoanThu()));
        colTkLoai.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().isTuNguyen() ? "Tự nguyện" : "Bắt buộc"));
        colTkLoai.setCellFactory(col -> createBadgeCell(val ->
                "Bắt buộc".equals(val) ? "badge-info" : "badge-success"));
        colTkSoHoNop.setCellValueFactory(c -> {
            ThongKeDong d = c.getValue();
            String text = d.isTuNguyen()
                    ? (d.getSoHoDaNop() + " hộ")
                    : (d.getSoHoDaNop() + " / " + d.getTongSoHo());
            return new SimpleStringProperty(text);
        });
        colTkPhaiThu.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().isTuNguyen() ? "—" : ThongKeService.formatMoney(c.getValue().getTongPhaiThu())));
        colTkDaThu.setCellValueFactory(c -> new SimpleStringProperty(
                ThongKeService.formatMoney(c.getValue().getTongDaThu())));
        colTkConThieu.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().isTuNguyen() ? "—" : ThongKeService.formatMoney(c.getValue().getTongConThieu())));
        colTkTyLe.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().isTuNguyen() ? "—" : ThongKeService.formatPercent(c.getValue().getTyLeHoanThanh())));

        tblThongKe.setItems(thongKeRows);
        onLocThongKe();
    }

    @FXML
    public void onLocThongKe() {
        LocalDate tuNgay = dpTuNgay != null ? dpTuNgay.getValue() : null;
        LocalDate denNgay = dpDenNgay != null ? dpDenNgay.getValue() : null;
        if (tuNgay != null && denNgay != null && denNgay.isBefore(tuNgay)) {
            showAlert(Alert.AlertType.WARNING, "Khoảng ngày không hợp lệ",
                    "Đến ngày phải lớn hơn hoặc bằng Từ ngày.");
            return;
        }

        try {
            KyThu ky = cbKyThongKe.getValue();
            String loai = cbLoaiKhoanThu.getValue();
            KhoanThu kt = cbKhoanThuCuThe.getValue();

            ThongKeTongHop tongHop = thongKeService.getThongKe(
                    ky != null ? ky.getId() : null,
                    loai,
                    kt != null ? kt.getId() : null,
                    tuNgay,
                    denNgay
            );
            lastThongKe = tongHop;
            thongKeRows.setAll(tongHop.getDanhSachDong());

            lblTongPhaiThu.setText(ThongKeService.formatMoney(tongHop.getTongPhaiThuBatBuoc()) + " VNĐ");
            lblTongPhaiThuSub.setText(ky != null
                    ? ("Định mức bắt buộc Kỳ " + String.format("%02d/%d", ky.getThang(), ky.getNam()))
                    : "Tổng định mức bắt buộc tất cả kỳ");

            lblTongDaThuHopLe.setText(ThongKeService.formatMoney(tongHop.getTongDaThuBatBuoc()) + " VNĐ");
            lblTongDaThuSub.setText("Đạt " + ThongKeService.formatPercent(tongHop.getTyLeBatBuoc()) + " kế hoạch bắt buộc");

            lblTongConThieu.setText(ThongKeService.formatMoney(tongHop.getTongConThieuBatBuoc()) + " VNĐ");
            lblTongConThieuSub.setText(tongHop.getSoHoChuaHoanThanh() + " hộ chưa hoàn thành nghĩa vụ phí");

            lblTongTuNguyen.setText(ThongKeService.formatMoney(tongHop.getTongDaThuTuNguyen()) + " VNĐ");
            lblTongTuNguyenSub.setText(tongHop.getSoHoThamGiaTuNguyen() + " hộ tham gia đóng góp tự nguyện");

            lblTongTyLeBatBuoc.setText("Tổng tỷ lệ bắt buộc: " + ThongKeService.formatPercent(tongHop.getTyLeBatBuoc()));
            lblTongThucThuToanKy.setText("Tổng thực thu toàn kỳ (Bắt buộc + Tự nguyện): "
                    + ThongKeService.formatMoney(tongHop.getTongThucThuToanKy()) + " VNĐ");

            if (lblProgressTitle != null) {
                String kyTxt = ky != null ? ("Kỳ " + String.format("%02d/%d", ky.getThang(), ky.getNam())) : "Tất cả kỳ";
                lblProgressTitle.setText("Biểu đồ tỷ lệ hoàn thành thu phí — " + kyTxt);
            }

            renderProgressBars(tongHop.getDanhSachDong());
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi tải thống kê thu phí", e.getMessage());
        }
    }

    private void renderProgressBars(List<ThongKeDong> rows) {
        if (vboxProgressBars == null) return;
        vboxProgressBars.getChildren().clear();

        if (rows.isEmpty()) {
            Label empty = new Label("Không có dữ liệu khoản thu phù hợp bộ lọc hiện tại.");
            empty.getStyleClass().add("caption");
            vboxProgressBars.getChildren().add(empty);
            return;
        }

        int bbIndex = 0;
        for (ThongKeDong d : rows) {
            VBox item = new VBox(5.0);
            HBox header = new HBox(8.0);
            header.setAlignment(Pos.CENTER_LEFT);

            Label lblName = new Label(d.getTenKhoanThu());
            lblName.getStyleClass().add("field-label");

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Label lblRight = new Label();
            ProgressBar pb = new ProgressBar();
            pb.setMaxWidth(Double.MAX_VALUE);

            if (d.isTuNguyen()) {
                lblRight.setText(ThongKeService.formatMoney(d.getTongDaThu()) + " VNĐ (" + d.getSoHoDaNop() + " hộ tham gia)");
                lblRight.getStyleClass().add("text-success");
                pb.setProgress(d.getTongDaThu().signum() > 0 ? 1.0 : 0.0);
                pb.getStyleClass().add("progress-green");
            } else {
                lblRight.setText(ThongKeService.formatMoney(d.getTongDaThu()) + " / "
                        + ThongKeService.formatMoney(d.getTongPhaiThu()) + " VNĐ ("
                        + ThongKeService.formatPercent(d.getTyLeHoanThanh()) + ")");
                lblRight.getStyleClass().add(bbIndex % 2 == 0 ? "text-accent" : "text-navy");
                pb.setProgress(Math.max(0.0, Math.min(1.0, d.getTyLeHoanThanh() / 100.0)));
                pb.getStyleClass().add(bbIndex % 2 == 0 ? "progress-blue" : "progress-dark");
                bbIndex++;
            }

            header.getChildren().addAll(lblName, spacer, lblRight);
            item.getChildren().addAll(header, pb);
            vboxProgressBars.getChildren().add(item);
        }
    }

    @FXML
    public void onExportThongKeExcel() {
        if (lastThongKe == null || lastThongKe.getDanhSachDong().isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Không có dữ liệu", "Không có dữ liệu thống kê để xuất Excel.");
            return;
        }

        KyThu ky = cbKyThongKe.getValue();
        String kyLabel = ky != null ? ("Kỳ " + String.format("%02d/%d", ky.getThang(), ky.getNam())) : "Tất cả kỳ";
        String kyFile = ky != null ? String.format("%02d_%d", ky.getThang(), ky.getNam()) : "TatCaKy";

        File out = chooseExcelSaveFile("ThongKe_ThuPhi_" + kyFile + "_" + LocalDate.now() + ".xlsx", btnExportThongKeExcel);
        if (out == null) return;

        try {
            LocalDate tuNgay = dpTuNgay != null ? dpTuNgay.getValue() : null;
            LocalDate denNgay = dpDenNgay != null ? dpDenNgay.getValue() : null;
            boolean ok = thongKeService.exportThongKe(lastThongKe, kyLabel, tuNgay, denNgay, out);
            notifyExportResult(ok, out);
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi xuất Excel", e.getMessage());
        }
    }

    // =========================================================================
    // Helper giao diện chung
    // =========================================================================

    private void setupKyThuCombo(ComboBox<KyThu> combo, boolean selectLatest) {
        if (combo == null) return;
        List<KyThu> items = new ArrayList<>();
        items.add(null);
        items.addAll(allKyThu);
        combo.setItems(FXCollections.observableArrayList(items));
        combo.setConverter(new StringConverter<>() {
            @Override
            public String toString(KyThu ky) {
                if (ky == null) return "Tất cả kỳ thu";
                return String.format("Kỳ %02d/%d", ky.getThang(), ky.getNam());
            }

            @Override
            public KyThu fromString(String s) {
                return null;
            }
        });
        if (selectLatest) {
            selectLatestKy(combo);
        } else {
            combo.getSelectionModel().selectFirst();
        }
    }

    private void selectLatestKy(ComboBox<KyThu> combo) {
        if (combo == null || combo.getItems().isEmpty()) return;
        if (combo.getItems().size() > 1) {
            combo.getSelectionModel().select(1);
        } else {
            combo.getSelectionModel().selectFirst();
        }
    }

    private void setupKhoanThuCombo(ComboBox<KhoanThu> combo, List<KhoanThu> source) {
        if (combo == null) return;
        List<KhoanThu> items = new ArrayList<>();
        items.add(null);
        items.addAll(source);
        combo.setItems(FXCollections.observableArrayList(items));
        combo.setConverter(new StringConverter<>() {
            @Override
            public String toString(KhoanThu kt) {
                if (kt == null) return "Tất cả khoản thu";
                return kt.getTenKhoanThu();
            }

            @Override
            public KhoanThu fromString(String s) {
                return null;
            }
        });
        combo.getSelectionModel().selectFirst();
    }

    private File chooseExcelSaveFile(String initialFileName, Button anchor) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Lưu tệp báo cáo Excel (.xlsx)");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel Workbook (*.xlsx)", "*.xlsx"));
        chooser.setInitialFileName(initialFileName);

        Stage owner = (anchor != null && anchor.getScene() != null)
                ? (Stage) anchor.getScene().getWindow() : null;
        File output = chooser.showSaveDialog(owner);
        if (output == null) return null;
        if (!output.getName().toLowerCase().endsWith(".xlsx")) {
            output = new File(output.getParentFile(), output.getName() + ".xlsx");
        }
        return output;
    }

    private void notifyExportResult(boolean ok, File out) {
        if (ok) {
            showAlert(Alert.AlertType.INFORMATION, "Xuất Excel thành công",
                    "Đã xuất tệp báo cáo tới:\n" + out.getAbsolutePath());
        } else {
            showAlert(Alert.AlertType.ERROR, "Xuất Excel thất bại",
                    "Không thể ghi tệp Excel. Kiểm tra xem tệp có đang mở ở ứng dụng khác không.");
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