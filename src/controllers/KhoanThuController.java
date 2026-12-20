package controllers;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.scene.transform.Scale;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;
import javafx.util.converter.LocalDateStringConverter;
import models.HoKhau;
import models.KhoanThu;
import models.KyThu;
import models.PhieuThu;
import services.KhoanThuService;
import utils.SessionManager;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.IntStream;

public class KhoanThuController {
    private static final String BAT_BUOC = "Bắt buộc";
    private static final String TU_NGUYEN = "Tự nguyện";
    private static final String AP_DUNG = "Đang áp dụng";
    private static final String NGUNG = "Ngừng áp dụng";
    private static final ZoneId MUI_GIO = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter NGAY = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter THANG_NAM = DateTimeFormatter.ofPattern("MM/uuuu");

    private final KhoanThuService service = new KhoanThuService();
    private final NumberFormat dinhDangSo = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
    private final Map<Integer, HoKhau> hoTheoId = new LinkedHashMap<>();
    private final Map<Integer, String> tenKhoanThuTheoId = new LinkedHashMap<>();
    private boolean dangNapKyThu;

    @FXML private TableView<KhoanThu> tblKhoanThu;
    @FXML private TableColumn<KhoanThu, String> colMaKhoanThu, colTenKhoanThu, colLoai, colTrangThai;
    @FXML private TableColumn<KhoanThu, BigDecimal> colDonGia;
    @FXML private TableColumn<KhoanThu, LocalDate> colNgayHieuLuc, colNgayKetThuc;
    @FXML private Label lblCountBatBuoc, lblCountTuNguyen, lblSelectedCode, lblKhoanThuSummary;
    @FXML private Label lblTongDonGiaBatBuoc, lblFormTitle, lblFormSubtitle, lblLoaiBadge;
    @FXML private TextField txtMaKhoanThu, txtTenKhoanThu, txtDonGia;
    @FXML private ComboBox<String> cbLoaiKhoanThu, cbTrangThai;
    @FXML private DatePicker dpNgayHieuLuc, dpNgayKetThuc;
    @FXML private Button btnSaveKhoanThu;

    @FXML private ComboBox<KyThu> cbKyThu;
    @FXML private DatePicker dpHanNop;
    @FXML private Button btnExportKyThuExcel, btnPrintThongBao;
    @FXML private Label lblKyThuNotice, lblTongPhieuThu, lblTongPhaiThuKy, lblSoHoHoanThanh, lblSoHoChuaDu;
    @FXML private Label lblBangKyThuTitle, lblHanNopBadge, lblKyThuFooter;
    @FXML private TableView<PhieuThu> tblPhieuThuKy;
    @FXML private TableColumn<PhieuThu, String> colKyMaCanHo, colKyChuHo, colKyKhoanThu, colKyTrangThai;
    @FXML private TableColumn<PhieuThu, BigDecimal> colKyDienTich, colKyPhaiNop, colKyDaNop;

    @FXML
    private void initialize() {
        dinhDangSo.setMaximumFractionDigits(2);
        try {
            if (tblKhoanThu != null) {
                khoiTaoDanhMuc();
            } else {
                khoiTaoKyThu();
            }
        } catch (SQLException | RuntimeException e) {
            thongBao(Alert.AlertType.ERROR, "Không thể tải dữ liệu", e.getMessage(), null);
        }
    }

    private void khoiTaoDanhMuc() throws SQLException {
        ganCot(colMaKhoanThu, KhoanThu::getMaKhoanThu);
        ganCot(colTenKhoanThu, KhoanThu::getTenKhoanThu);
        ganCot(colLoai, kt -> laBatBuoc(kt) ? BAT_BUOC : TU_NGUYEN);
        ganCot(colTrangThai, kt -> dangApDung(kt) ? AP_DUNG : NGUNG);
        ganCotDinhDang(colDonGia, KhoanThu::getDonGia, dinhDangSo::format);
        ganCotDinhDang(colNgayHieuLuc, KhoanThu::getNgayHieuLuc, NGAY::format);
        ganCotDinhDang(colNgayKetThuc, KhoanThu::getNgayKetThuc, NGAY::format);
        cbLoaiKhoanThu.getItems().setAll(BAT_BUOC, TU_NGUYEN);
        cbTrangThai.getItems().setAll(AP_DUNG, NGUNG);
        dinhDangNgay(dpNgayHieuLuc, dpNgayKetThuc);
        tblKhoanThu.getSelectionModel().selectedItemProperty().addListener((p, cu, moi) -> hienThiKhoanThu(moi));
        cbLoaiKhoanThu.valueProperty().addListener((p, cu, moi) -> capNhatFormKhoanThu());
        cbTrangThai.valueProperty().addListener((p, cu, moi) -> capNhatFormKhoanThu());
        hienThiKhoanThu(null);
        napDanhMuc(0);
    }

    private void napDanhMuc(int id) throws SQLException {
        List<KhoanThu> danhMuc = service.getAllKhoanThu();
        tblKhoanThu.getItems().setAll(danhMuc);
        long batBuoc = danhMuc.stream().filter(this::laBatBuoc).count();
        lblCountBatBuoc.setText(batBuoc + " khoản bắt buộc");
        lblCountTuNguyen.setText((danhMuc.size() - batBuoc) + " đợt tự nguyện");
        lblKhoanThuSummary.setText(danhMuc.size() + " khoản thu và đợt đóng góp");
        LocalDate homNay = LocalDate.now(MUI_GIO);
        BigDecimal tongDonGia = danhMuc.stream().filter(this::laBatBuoc).filter(this::dangApDung)
                .filter(kt -> !homNay.isBefore(kt.getNgayHieuLuc()))
                .filter(kt -> kt.getNgayKetThuc() == null || !homNay.isAfter(kt.getNgayKetThuc()))
                .map(KhoanThu::getDonGia).reduce(BigDecimal.ZERO, BigDecimal::add);
        lblTongDonGiaBatBuoc.setText("Tổng đơn giá bắt buộc: " + dinhDangSo.format(tongDonGia) + " VNĐ/m²/tháng");
        danhMuc.stream().filter(kt -> kt.getId() == id).findFirst()
                .ifPresent(kt -> tblKhoanThu.getSelectionModel().select(kt));
    }

    private void hienThiKhoanThu(KhoanThu kt) {
        boolean taoMoi = kt == null;
        txtMaKhoanThu.setText(taoMoi ? "" : kt.getMaKhoanThu());
        txtTenKhoanThu.setText(taoMoi ? "" : kt.getTenKhoanThu());
        txtTenKhoanThu.setEditable(taoMoi);
        cbLoaiKhoanThu.setDisable(!taoMoi);
        cbLoaiKhoanThu.setValue(taoMoi || laBatBuoc(kt) ? BAT_BUOC : TU_NGUYEN);
        cbTrangThai.setValue(taoMoi || dangApDung(kt) ? AP_DUNG : NGUNG);
        txtDonGia.setText(taoMoi ? "" : dinhDangSo.format(kt.getDonGia()));
        dpNgayHieuLuc.setValue(taoMoi ? LocalDate.now(MUI_GIO) : kt.getNgayHieuLuc());
        dpNgayKetThuc.setValue(taoMoi ? null : kt.getNgayKetThuc());
        dpNgayHieuLuc.setDisable(!taoMoi);
        dpNgayKetThuc.setDisable(!taoMoi);
        lblSelectedCode.setText(taoMoi ? "Chưa chọn" : kt.getMaKhoanThu());
        lblFormTitle.setText(taoMoi ? "Tạo khoản thu" : "Cấu hình khoản thu");
        lblFormSubtitle.setText(taoMoi ? "Mã khoản thu được hệ thống tạo khi lưu."
                : "Có thể đổi đơn giá hoặc ngừng khoản bắt buộc đang áp dụng.");
        capNhatFormKhoanThu();
    }

    private void capNhatFormKhoanThu() {
        KhoanThu kt = tblKhoanThu.getSelectionModel().getSelectedItem();
        boolean suaDuoc = kt != null && laBatBuoc(kt) && dangApDung(kt);
        boolean tuNguyen = TU_NGUYEN.equals(cbLoaiKhoanThu.getValue());
        lblLoaiBadge.setText(tuNguyen ? TU_NGUYEN : BAT_BUOC);
        cbTrangThai.setDisable(!suaDuoc);
        btnSaveKhoanThu.setDisable(kt != null && !suaDuoc);
        txtDonGia.setDisable(tuNguyen || kt != null && (!suaDuoc || NGUNG.equals(cbTrangThai.getValue())));
        if (tuNguyen) txtDonGia.setText("0");
        if (suaDuoc && NGUNG.equals(cbTrangThai.getValue())) txtDonGia.setText(dinhDangSo.format(kt.getDonGia()));
    }

    @FXML
    private void onResetKhoanThu() {
        tblKhoanThu.getSelectionModel().clearSelection();
        hienThiKhoanThu(null);
    }

    @FXML
    private void onSaveKhoanThu() {
        int id;
        try {
            KhoanThu kt = tblKhoanThu.getSelectionModel().getSelectedItem();
            if (kt == null) {
                id = taoKhoanThu(cbLoaiKhoanThu.getValue(), txtTenKhoanThu, txtDonGia,
                        dpNgayHieuLuc, dpNgayKetThuc, null);
            } else {
                id = kt.getId();
                int nguoiThucHien = SessionManager.getCurrentUserId();
                if (NGUNG.equals(cbTrangThai.getValue())) {
                    service.ngungApDung(id, nguoiThucHien);
                } else {
                    service.updateDonGia(id, docDonGia(txtDonGia), LocalDate.now(MUI_GIO), nguoiThucHien);
                }
            }
        } catch (SQLException | RuntimeException e) {
            thongBao(Alert.AlertType.ERROR, "Không thể lưu khoản thu", e.getMessage(), owner(tblKhoanThu));
            return;
        }
        lamMoiDanhMuc(id);
    }

    @FXML private void onNewBatBuoc() { moFormKhoanThu(BAT_BUOC); }
    @FXML private void onNewTuNguyen() { moFormKhoanThu(TU_NGUYEN); }

    @SuppressWarnings("unchecked")
    private void moFormKhoanThu(String loai) {
        try {
            FXMLLoader loader = loader("KhoanThuFormDialog.fxml");
            Parent root = loader.load();
            Map<String, Object> form = loader.getNamespace();
            Label title = (Label) form.get("lblDialogTitle");
            title.setText(loai.equals(BAT_BUOC) ? "Tạo khoản thu bắt buộc" : "Tạo đợt đóng góp tự nguyện");
            ComboBox<String> loaiInput = (ComboBox<String>) form.get("cbLoaiKhoanThu");
            loaiInput.getItems().setAll(BAT_BUOC, TU_NGUYEN);
            loaiInput.setValue(loai);
            loaiInput.setDisable(true);
            TextField ten = (TextField) form.get("txtTenKhoanThu");
            TextField gia = (TextField) form.get("txtDonGia");
            DatePicker batDau = (DatePicker) form.get("dpNgayHieuLuc");
            DatePicker ketThuc = (DatePicker) form.get("dpNgayKetThuc");
            TextArea moTa = (TextArea) form.get("txtMoTa");
            dinhDangNgay(batDau, ketThuc);
            batDau.setValue(LocalDate.now(MUI_GIO));
            if (TU_NGUYEN.equals(loai)) {
                gia.setText("0");
                gia.setDisable(true);
            }
            Stage dialog = taoCuaSo(root, title.getText(), owner(tblKhoanThu));
            ((Button) form.get("btnCancel")).setOnAction(e -> dialog.close());
            ((Button) form.get("btnSaveKhoanThu")).setOnAction(e -> {
                int id;
                try {
                    id = taoKhoanThu(loai, ten, gia, batDau, ketThuc, moTa.getText());
                } catch (SQLException | RuntimeException ex) {
                    loiForm(form, ex.getMessage());
                    return;
                }
                dialog.close();
                lamMoiDanhMuc(id);
            });
            dialog.show();
        } catch (IOException e) {
            thongBao(Alert.AlertType.ERROR, "Không thể mở form khoản thu", e.getMessage(), owner(tblKhoanThu));
        }
    }

    private int taoKhoanThu(String loai, TextField ten, TextField gia, DatePicker batDau,
                            DatePicker ketThuc, String moTa) throws SQLException {
        boolean tuNguyen = TU_NGUYEN.equals(loai);
        KhoanThu kt = new KhoanThu();
        kt.setTenKhoanThu(ten.getText().trim());
        kt.setDonGia(tuNguyen ? BigDecimal.ZERO : docDonGia(gia));
        kt.setNgayHieuLuc(docNgay(batDau));
        kt.setNgayKetThuc(docNgay(ketThuc));
        kt.setMoTa(moTa == null || moTa.isBlank() ? null : moTa.trim());
        int nguoiThucHien = SessionManager.getCurrentUserId();
        return tuNguyen ? service.createKhoanThuTuNguyen(kt, nguoiThucHien)
                : service.createKhoanThuBatBuoc(kt, nguoiThucHien);
    }

    private void lamMoiDanhMuc(int id) {
        try {
            napDanhMuc(id);
        } catch (SQLException e) {
            thongBao(Alert.AlertType.WARNING, "Đã lưu khoản thu", "Không tải lại được danh mục: " + e.getMessage(),
                    owner(tblKhoanThu));
        }
    }

    private void khoiTaoKyThu() throws SQLException {
        cbKyThu.setConverter(new StringConverter<>() {
            @Override public String toString(KyThu ky) { return ky == null ? "" : thangNam(ky); }
            @Override public KyThu fromString(String text) { throw new UnsupportedOperationException(); }
        });
        dinhDangNgay(dpHanNop);
        ganCot(colKyMaCanHo, p -> maCanHo(p.getHoKhauId()));
        ganCot(colKyChuHo, p -> tenChuHo(p.getHoKhauId()));
        ganCot(colKyKhoanThu, p -> tenKhoanThu(p.getKhoanThuId()));
        ganCot(colKyTrangThai, p -> switch (p.getTrangThai()) {
            case "DA_NOP" -> "Đã nộp";
            case "NOP_MOT_PHAN" -> "Nộp một phần";
            default -> "Chưa nộp";
        });
        ganCotDinhDang(colKyDienTich, PhieuThu::getDienTichApDung, dinhDangSo::format);
        ganCotDinhDang(colKyPhaiNop, PhieuThu::getSoTienPhaiNop, dinhDangSo::format);
        ganCotDinhDang(colKyDaNop, PhieuThu::getSoTienDaNop, dinhDangSo::format);
        lamTrongBangKyThu();
        napKyThu(0);
    }

    private void napKyThu(int maKy) throws SQLException {
        List<KyThu> ds = service.getAllKyThu();
        dangNapKyThu = true;
        try {
            cbKyThu.getItems().setAll(ds);
            cbKyThu.setValue(ds.stream().filter(ky -> ky.getId() == maKy).findFirst()
                    .orElse(ds.isEmpty() ? null : ds.get(0)));
        } finally {
            dangNapKyThu = false;
        }
        hienThiKyThu();
    }

    @FXML
    private void onSelectKyThu() {
        if (dangNapKyThu) return;
        try {
            hienThiKyThu();
        } catch (SQLException e) {
            thongBao(Alert.AlertType.ERROR, "Không tải được phiếu thu", e.getMessage(), owner(tblPhieuThuKy));
        }
    }

    private void hienThiKyThu() throws SQLException {
        lamTrongBangKyThu();
        KyThu ky = cbKyThu.getValue();
        if (ky == null) return;
        List<PhieuThu> phieu = service.getChiTietPhieuThu(ky.getId());
        hoTheoId.putAll(service.getThongTinHoCuaKyThu(ky.getId()));
        for (KhoanThu kt : service.getAllKhoanThu()) {
            tenKhoanThuTheoId.put(kt.getId(), kt.getTenKhoanThu());
        }
        tblPhieuThuKy.getItems().setAll(phieu);
        dpHanNop.setValue(ky.getHanNop());
        lblBangKyThuTitle.setText("Phiếu thu kỳ " + thangNam(ky));
        lblHanNopBadge.setText("Hạn nộp: " + NGAY.format(ky.getHanNop()));
        lblKyThuNotice.setText("Đơn giá và diện tích được lấy từ phiếu đã lưu của kỳ " + thangNam(ky) + ".");
        lblKyThuFooter.setText(phieu.size() + " phiếu thu");
        lblTongPhieuThu.setText(phieu.size() + " phiếu");
        Map<Integer, Boolean> trangThaiHo = new LinkedHashMap<>();
        BigDecimal tong = BigDecimal.ZERO;
        for (PhieuThu p : phieu) {
            tong = tong.add(p.getSoTienPhaiNop());
            trangThaiHo.merge(p.getHoKhauId(), p.getSoTienConThieu().signum() == 0, Boolean::logicalAnd);
        }
        long daNop = trangThaiHo.values().stream().filter(Boolean::booleanValue).count();
        lblTongPhaiThuKy.setText(dinhDangSo.format(tong) + " VNĐ");
        lblSoHoHoanThanh.setText(daNop + " hộ");
        lblSoHoChuaDu.setText((trangThaiHo.size() - daNop) + " hộ");
        btnExportKyThuExcel.setDisable(phieu.isEmpty());
        btnPrintThongBao.setDisable(phieu.isEmpty());
    }

    private void lamTrongBangKyThu() {
        tblPhieuThuKy.getItems().clear();
        hoTheoId.clear();
        tenKhoanThuTheoId.clear();
        lblBangKyThuTitle.setText("Bảng tổng hợp phiếu thu theo kỳ");
        lblHanNopBadge.setText("Hạn nộp: —");
        lblKyThuNotice.setText("Chọn kỳ thu hoặc lập kỳ mới để xem phiếu.");
        lblKyThuFooter.setText("0 phiếu thu");
        lblTongPhieuThu.setText("0 phiếu");
        lblTongPhaiThuKy.setText("0 VNĐ");
        lblSoHoHoanThanh.setText("0 hộ");
        lblSoHoChuaDu.setText("0 hộ");
        btnExportKyThuExcel.setDisable(true);
        btnPrintThongBao.setDisable(true);
    }

    @FXML
    @SuppressWarnings("unchecked")
    private void onLapKyThu() {
        try {
            FXMLLoader loader = loader("KyThuFormDialog.fxml");
            Parent root = loader.load();
            Map<String, Object> form = loader.getNamespace();
            ComboBox<Integer> thang = (ComboBox<Integer>) form.get("cbThang");
            thang.getItems().setAll(IntStream.rangeClosed(1, 12).boxed().toList());
            TextField nam = (TextField) form.get("txtNam");
            TextField ten = (TextField) form.get("txtTenKyThu");
            DatePicker han = (DatePicker) form.get("dpHanNop");
            dinhDangNgay(han);
            LocalDate homNay = LocalDate.now(MUI_GIO);
            thang.setValue(homNay.getMonthValue());
            nam.setText(Integer.toString(homNay.getYear()));
            LocalDate hanDeXuat = dpHanNop.getValue();
            han.setValue(hanDeXuat == null || hanDeXuat.isBefore(homNay) ? YearMonth.from(homNay).atEndOfMonth() : hanDeXuat);
            Stage dialog = taoCuaSo(root, "Lập kỳ thu hàng tháng", owner(tblPhieuThuKy));
            ((Button) form.get("btnCancel")).setOnAction(e -> dialog.close());
            ((Button) form.get("btnConfirmLapKy")).setOnAction(e -> {
                int id;
                List<String> thieuDienTich;
                try {
                    if (thang.getValue() == null || !nam.getText().trim().matches("[0-9]{4}")) {
                        throw new IllegalArgumentException("Hãy chọn tháng và nhập năm gồm 4 chữ số.");
                    }
                    int namKy = Integer.parseInt(nam.getText().trim());
                    String ghiChu = ten.getText().trim();
                    thieuDienTich = service.getCanHoThieuDienTich();
                    id = service.lapKyThu(thang.getValue(), namKy, docNgay(han), ghiChu.isEmpty() ? null : ghiChu);
                } catch (SQLException | RuntimeException ex) {
                    loiForm(form, ex.getMessage());
                    return;
                }
                dialog.close();
                try {
                    napKyThu(id);
                    if (!thieuDienTich.isEmpty()) {
                        lblKyThuNotice.setText("Đã lập kỳ. Căn hộ cần bổ sung diện tích: "
                                + String.join(", ", thieuDienTich));
                    }
                } catch (SQLException ex) {
                    thongBao(Alert.AlertType.WARNING, "Đã lập kỳ thu", "Không tải lại được kỳ thu: " + ex.getMessage(),
                            owner(tblPhieuThuKy));
                }
            });
            dialog.show();
        } catch (IOException e) {
            thongBao(Alert.AlertType.ERROR, "Không thể mở form lập kỳ", e.getMessage(), owner(tblPhieuThuKy));
        }
    }

    @FXML
    private void onExportKyThuExcel() {
        KyThu ky = cbKyThu.getValue();
        if (ky == null) return;
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Xuất thông báo thu");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel (.xlsx)", "*.xlsx"));
        chooser.setInitialFileName("Thong-bao-thu-" + ky.getNam() + "-" + ky.getThang() + ".xlsx");
        File file = chooser.showSaveDialog(owner(tblPhieuThuKy));
        if (file == null) return;
        try {
            if (service.xuatThongBaoThu(ky.getId(), file)) {
                lblKyThuNotice.setText("Đã xuất " + file.getName());
            } else {
                thongBao(Alert.AlertType.ERROR, "Không thể xuất Excel", "Kiểm tra thư mục đích và quyền ghi tệp.",
                        owner(tblPhieuThuKy));
            }
        } catch (SQLException | RuntimeException e) {
            thongBao(Alert.AlertType.ERROR, "Không thể xuất Excel", e.getMessage(), owner(tblPhieuThuKy));
        }
    }

    @FXML
    private void onPrintThongBao() {
        KyThu ky = cbKyThu.getValue();
        if (ky == null || tblPhieuThuKy.getItems().isEmpty()) return;
        Window owner = owner(tblPhieuThuKy);
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            thongBao(Alert.AlertType.WARNING, "Không tìm thấy máy in", "Hãy chọn máy in trong Windows.", owner);
            return;
        }
        if (!job.showPrintDialog(owner)) return;
        try {
            Map<Integer, List<PhieuThu>> theoHo = new LinkedHashMap<>();
            for (PhieuThu phieu : tblPhieuThuKy.getItems()) {
                theoHo.computeIfAbsent(phieu.getHoKhauId(), id -> new ArrayList<>()).add(phieu);
            }
            for (List<PhieuThu> phieu : theoHo.values()) {
                for (int batDau = 0; batDau < phieu.size(); batDau += 12) {
                    VBox trang = trangThongBao(ky, phieu, batDau);
                    var page = job.getJobSettings().getPageLayout();
                    trang.setPrefWidth(page.getPrintableWidth());
                    new Scene(trang);
                    trang.applyCss();
                    double cao = trang.prefHeight(page.getPrintableWidth());
                    trang.resize(page.getPrintableWidth(), cao);
                    trang.layout();
                    if (cao > page.getPrintableHeight()) {
                        double tyLe = page.getPrintableHeight() / cao;
                        trang.getTransforms().add(new Scale(tyLe, tyLe));
                    }
                    if (!job.printPage(trang)) throw new IllegalStateException("Máy in không nhận được trang in.");
                }
            }
            if (!job.endJob()) throw new IllegalStateException("Máy in không nhận được lệnh in.");
        } catch (RuntimeException e) {
            job.cancelJob();
            thongBao(Alert.AlertType.ERROR, "Không thể in thông báo thu", e.getMessage(), owner);
        }
    }

    private VBox trangThongBao(KyThu ky, List<PhieuThu> phieu, int batDau) {
        int hoId = phieu.get(0).getHoKhauId();
        Label title = new Label("THÔNG BÁO THU PHÍ KỲ " + thangNam(ky));
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        GridPane bang = new GridPane();
        bang.setHgap(12);
        bang.setVgap(8);
        for (double rong : new double[]{46, 25, 29}) {
            ColumnConstraints cot = new ColumnConstraints();
            cot.setPercentWidth(rong);
            bang.getColumnConstraints().add(cot);
        }
        bang.addRow(0, new Label("Khoản thu"), new Label("Diện tích (m²)"), new Label("Phải nộp (VNĐ)"));
        int ketThuc = Math.min(batDau + 12, phieu.size());
        for (int i = batDau; i < ketThuc; i++) {
            PhieuThu p = phieu.get(i);
            bang.addRow(i - batDau + 1, nhanIn(tenKhoanThu(p.getKhoanThuId())),
                    nhanIn(dinhDangSo.format(p.getDienTichApDung())), nhanIn(dinhDangSo.format(p.getSoTienPhaiNop())));
        }
        BigDecimal tong = phieu.stream().map(PhieuThu::getSoTienPhaiNop).reduce(BigDecimal.ZERO, BigDecimal::add);
        VBox trang = new VBox(12, title, nhanIn("Căn hộ " + maCanHo(hoId) + " · Chủ hộ " + tenChuHo(hoId)),
                new Label("Hạn nộp: " + ky.getHanNop().format(NGAY)), bang,
                new Label("Tổng phải nộp: " + dinhDangSo.format(tong) + " VNĐ"));
        trang.setPadding(new Insets(12));
        return trang;
    }

    private Label nhanIn(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        return label;
    }

    private <S, T> void ganCot(TableColumn<S, T> cot, Function<S, T> giaTri) {
        cot.setCellValueFactory(row -> new ReadOnlyObjectWrapper<>(giaTri.apply(row.getValue())));
    }

    private <S, T> void ganCotDinhDang(TableColumn<S, T> cot, Function<S, T> giaTri,
                                     Function<T, String> dinhDang) {
        ganCot(cot, giaTri);
        cot.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : dinhDang.apply(item));
            }
        });
    }

    private boolean laBatBuoc(KhoanThu kt) { return "BAT_BUOC".equals(kt.getLoaiKhoanThu()); }
    private boolean dangApDung(KhoanThu kt) { return "DANG_AP_DUNG".equals(kt.getTrangThai()); }
    private String thangNam(KyThu ky) { return YearMonth.of(ky.getNam(), ky.getThang()).format(THANG_NAM); }
    private String tenKhoanThu(int id) { return tenKhoanThuTheoId.getOrDefault(id, "Khoản thu " + id); }

    private String maCanHo(int id) {
        HoKhau ho = hoTheoId.get(id);
        return ho == null ? Integer.toString(id) : ho.getMaCanHo();
    }

    private String tenChuHo(int id) {
        HoKhau ho = hoTheoId.get(id);
        return ho == null ? "" : ho.getTenChuHo();
    }

    private void dinhDangNgay(DatePicker... inputs) {
        for (DatePicker input : inputs) input.setConverter(new LocalDateStringConverter(NGAY, NGAY));
    }

    private LocalDate docNgay(DatePicker input) {
        String text = input.getEditor().getText().trim();
        if (text.isEmpty()) return null;
        try {
            return LocalDate.parse(text, NGAY);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Ngày phải có định dạng dd/MM/yyyy.");
        }
    }

    private BigDecimal docDonGia(TextField input) {
        String text = input.getText().trim();
        if (text.matches("[0-9]{1,3}(\\.[0-9]{3})+(,[0-9]{1,2})?")) {
            text = text.replace(".", "");
        } else if (!text.matches("[0-9]+([,.][0-9]{1,2})?")) {
            throw new IllegalArgumentException("Nhập đơn giá hợp lệ, ví dụ 5000 hoặc 5.000,50.");
        }
        return new BigDecimal(text.replace(',', '.'));
    }

    private FXMLLoader loader(String file) {
        return new FXMLLoader(getClass().getResource("/views/khoanthu/" + file));
    }

    private Window owner(Node control) {
        return control.getScene() == null ? null : control.getScene().getWindow();
    }

    private Stage taoCuaSo(Parent root, String title, Window owner) {
        Stage cuaSo = new Stage();
        if (owner != null) cuaSo.initOwner(owner);
        cuaSo.initModality(Modality.WINDOW_MODAL);
        cuaSo.setTitle(title);
        cuaSo.setScene(new Scene(root));
        return cuaSo;
    }

    private void loiForm(Map<String, Object> form, String loi) {
        Label label = (Label) form.get("lblFormError");
        label.setText(loi);
        label.setVisible(true);
        label.setManaged(true);
    }

    private void thongBao(Alert.AlertType type, String title, String message, Window owner) {
        Alert alert = new Alert(type);
        if (owner != null) alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.show();
    }
}
