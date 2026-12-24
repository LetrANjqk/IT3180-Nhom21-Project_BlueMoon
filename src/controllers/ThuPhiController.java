package controllers;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.scene.transform.Scale;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;
import javafx.util.converter.LocalDateStringConverter;
import models.CongNoItem;
import models.HoKhau;
import models.KhoanThu;
import models.KyThu;
import models.NopTien;
import models.PhieuThu;
import services.ThuPhiService;
import utils.SessionManager;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ThuPhiController {
    private static final String TIEN_MAT = "Tiền mặt";
    private static final String CHUYEN_KHOAN = "Chuyển khoản";
    private static final String CHUA_NOP = "Chưa nộp";
    private static final String NOP_MOT_PHAN = "Nộp một phần";
    private static final DateTimeFormatter NGAY = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter THANG_NAM = DateTimeFormatter.ofPattern("MM/uuuu");

    private final ThuPhiService service = new ThuPhiService();
    private final NumberFormat dinhDangTien = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
    private Map<Integer, KhoanThu> danhMuc = Map.of();
    private Map<Integer, KyThu> danhSachKy = Map.of();
    private List<PhieuThu> phieuCanThu = List.of();

    @FXML private Label lblKyHienHanh, lblSoTienConThieuHint, lblHuyMaBienLai, lblLichSuTitle,
            lblTongDaNopHopLe, lblTongConThieu, lblLichSuFooter;
    @FXML private ComboBox<HoKhau> cbHoKhau;
    @FXML private ComboBox<Object> cbPhieuThuOrKhoanThu;
    @FXML private ComboBox<String> cbHinhThucNop;
    @FXML private DatePicker dpNgayNop;
    @FXML private TextField txtTimHo, txtSoTienNop, txtNguoiNop;
    @FXML private TextArea txtLyDoHuy;
    @FXML private Button btnGhiNhanNop, btnConfirmCancel, btnPrintBienLai, btnExportBienLaiExcel;
    @FXML private TableView<NopTien> tblLichSuNopTien;
    @FXML private TableColumn<NopTien, String> colMaBienLai, colKhoanThu, colHinhThuc, colTrangThai, colLyDoDieuChinh;
    @FXML private TableColumn<NopTien, LocalDate> colNgayNop;
    @FXML private TableColumn<NopTien, BigDecimal> colSoTien;

    @FXML private ComboBox<KyThu> cbKyCongNo;
    @FXML private ComboBox<KhoanThu> cbKhoanThuCongNo;
    @FXML private ComboBox<String> cbTrangThaiCongNo;
    @FXML private TextField txtMaCanHoCongNo;
    @FXML private Button btnLamMoiCongNo, btnXuatCongNo;
    @FXML private Label lblSoHoNo, lblTongTienNo, lblHoNopMotPhan, lblHoChuaNop,
            lblTieuDeCongNo, lblHanCongNo, lblFooterCongNo;
    @FXML private TableView<CongNoItem> tblCongNo;
    @FXML private TableColumn<CongNoItem, String> colMaCanHoNo, colChuHoNo, colSoDienThoaiNo,
            colKhoanThuNo, colTrangThaiNo;
    @FXML private TableColumn<CongNoItem, BigDecimal> colPhaiNopNo, colDaNopNo, colConThieuNo;
    @FXML private TableColumn<CongNoItem, Long> colQuaHanNo;

    @FXML
    private void initialize() {
        dinhDangTien.setMaximumFractionDigits(2);
        if (tblCongNo != null) {
            khoiTaoCongNo();
            return;
        }
        dpNgayNop.setConverter(new LocalDateStringConverter(NGAY, NGAY));
        LocalDate homNay = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        dpNgayNop.setValue(homNay);
        dpNgayNop.getEditor().setText(NGAY.format(homNay));
        dpNgayNop.valueProperty().addListener((p, cu, moi) -> napLuaChonKhoanThu());
        cbHinhThucNop.getItems().setAll(TIEN_MAT, CHUYEN_KHOAN);
        cbHinhThucNop.setValue(TIEN_MAT);
        cbHoKhau.setConverter(converter(this::tenHo));
        cbPhieuThuOrKhoanThu.setConverter(converter(this::tenLuaChon));
        ganCot(colMaBienLai, NopTien::getMaBienLai);
        ganCot(colKhoanThu, n -> tenKhoanThu(n.getKhoanThuId()));
        ganCot(colHinhThuc, n -> ThuPhiService.TIEN_MAT.equals(n.getHinhThuc()) ? TIEN_MAT : CHUYEN_KHOAN);
        ganCot(colTrangThai, n -> hopLe(n) ? "Hợp lệ" : "Đã hủy");
        ganCot(colLyDoDieuChinh, NopTien::getLyDoDieuChinh);
        ganCotDinhDang(colNgayNop, NopTien::getNgayNop, NGAY::format);
        ganCotDinhDang(colSoTien, NopTien::getSoTienNop, dinhDangTien::format);
        tblLichSuNopTien.getSelectionModel().selectedItemProperty().addListener((p, cu, moi) -> {
            txtLyDoHuy.clear();
            capNhatBienLaiChon(moi);
        });
        capNhatBienLaiChon(null);
        btnGhiNhanNop.setDisable(true);
        try {
            napDuLieuDanhMuc();
            FilteredList<HoKhau> danhSachHo = new FilteredList<>(
                    FXCollections.observableArrayList(service.getDanhSachHoKhau()), ho -> true);
            cbHoKhau.setItems(danhSachHo);
            txtTimHo.textProperty().addListener((p, cu, moi) -> {
                String tuKhoa = chuanHoaTimKiem(moi);
                danhSachHo.setPredicate(ho -> chuanHoaTimKiem(tenHo(ho)).contains(tuKhoa));
                HoKhau dangChon = cbHoKhau.getValue();
                if (dangChon != null && !danhSachHo.contains(dangChon)) cbHoKhau.setValue(null);
            });
        } catch (SQLException | RuntimeException e) {
            baoLoi("Không tải được danh mục thu phí", e);
        }
    }

    private void napDuLieuDanhMuc() throws SQLException {
        danhMuc = service.getDanhMucKhoanThu();
        danhSachKy = service.getDanhSachKyThu();
        lblKyHienHanh.setText(danhSachKy.values().stream().findFirst()
                .map(ky -> "Kỳ gần nhất " + thangNam(ky)).orElse("Chưa có kỳ thu"));
    }

    @FXML
    private void onSelectHoKhau() {
        HoKhau ho = cbHoKhau.getValue();
        txtNguoiNop.setText(ho == null ? "" : ho.getTenChuHo());
        try {
            napLichSuHo(0);
        } catch (SQLException e) {
            baoLoi("Không tải được khoản thu của hộ", e);
        }
    }

    private void napLichSuHo(int giaoDichId) throws SQLException {
        HoKhau ho = cbHoKhau.getValue();
        phieuCanThu = List.of();
        tblLichSuNopTien.getItems().clear();
        txtSoTienNop.clear();
        napLuaChonKhoanThu();
        lblLichSuTitle.setText(ho == null ? "Lịch sử giao dịch thu phí của hộ" : "Lịch sử · " + tenHo(ho));
        lblTongDaNopHopLe.setText("Đã nộp hợp lệ: 0 VNĐ");
        lblTongConThieu.setText("Còn thiếu: 0 VNĐ");
        if (ho == null) return;

        napDuLieuDanhMuc();
        phieuCanThu = service.getPhieuThuCanThu(ho.getId());
        List<NopTien> giaoDich = service.getLichSuNopTien(ho.getId());
        napLuaChonKhoanThu();
        tblLichSuNopTien.getItems().setAll(giaoDich);
        BigDecimal tongNop = giaoDich.stream().filter(this::hopLe).map(NopTien::getSoTienNop)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal tongThieu = phieuCanThu.stream().map(PhieuThu::getSoTienConThieu)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        lblTongDaNopHopLe.setText("Đã nộp hợp lệ: " + dinhDangTien.format(tongNop) + " VNĐ");
        lblTongConThieu.setText("Còn thiếu: " + dinhDangTien.format(tongThieu) + " VNĐ");
        lblLichSuFooter.setText(giaoDich.size() + " giao dịch");
        giaoDich.stream().filter(n -> n.getId() == giaoDichId).findFirst()
                .ifPresent(n -> tblLichSuNopTien.getSelectionModel().select(n));
    }

    private void napLuaChonKhoanThu() {
        cbPhieuThuOrKhoanThu.setValue(null);
        cbPhieuThuOrKhoanThu.getItems().clear();
        HoKhau ho = cbHoKhau.getValue();
        LocalDate ngay = dpNgayNop.getValue();
        if (ho != null && ho.isDangO() && ngay != null) {
            cbPhieuThuOrKhoanThu.getItems().addAll(phieuCanThu);
            danhMuc.values().stream().filter(k -> "TU_NGUYEN".equals(k.getLoaiKhoanThu()))
                    .filter(k -> "DANG_AP_DUNG".equals(k.getTrangThai()) && !ngay.isBefore(k.getNgayHieuLuc()))
                    .forEach(k -> cbPhieuThuOrKhoanThu.getItems().add(k));
        }
        onSelectKhoanThu();
    }

    @FXML
    private void onSelectKhoanThu() {
        Object luaChon = cbPhieuThuOrKhoanThu.getValue();
        btnGhiNhanNop.setDisable(luaChon == null);
        if (luaChon instanceof PhieuThu phieu) {
            lblSoTienConThieuHint.setText("Còn thiếu " + dinhDangTien.format(phieu.getSoTienConThieu()) + " VNĐ");
        } else if (luaChon instanceof KhoanThu khoan) {
            lblSoTienConThieuHint.setText(daHetHan(khoan, dpNgayNop.getValue())
                    ? "Đợt đã kết thúc. Cần xác nhận khi ghi nhận." : "Số tiền tự nguyện phải lớn hơn 0.");
        } else {
            lblSoTienConThieuHint.setText("Chọn khoản thu để xem số còn thiếu.");
        }
    }

    @FXML
    private void onGhiNhanNop() {
        HoKhau ho = cbHoKhau.getValue();
        Object luaChon = cbPhieuThuOrKhoanThu.getValue();
        if (ho == null || luaChon == null) return;
        NopTien giaoDich;
        try {
            BigDecimal tien = docSoTien();
            LocalDate ngay = docNgayNop();
            String hinhThuc = CHUYEN_KHOAN.equals(cbHinhThucNop.getValue())
                    ? ThuPhiService.CHUYEN_KHOAN : ThuPhiService.TIEN_MAT;
            int actor = SessionManager.getCurrentUserId();
            if (luaChon instanceof PhieuThu phieu) {
                giaoDich = service.recordPayment(phieu.getId(), ho.getId(), phieu.getKhoanThuId(),
                        tien, ngay, txtNguoiNop.getText(), hinhThuc, actor);
            } else {
                KhoanThu khoan = (KhoanThu) luaChon;
                boolean hetHan = daHetHan(khoan, ngay);
                if (hetHan && !xacNhanDongGopHetHan()) return;
                giaoDich = service.recordPayment(null, ho.getId(), khoan.getId(),
                        tien, ngay, txtNguoiNop.getText(), hinhThuc, actor, hetHan);
            }
        } catch (SQLException | RuntimeException e) {
            baoLoi("Không thể ghi nhận khoản nộp", e);
            return;
        }
        lamMoiSauGhi(giaoDich.getId(), "Đã ghi nhận " + giaoDich.getMaBienLai());
    }

    private boolean xacNhanDongGopHetHan() {
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION, "Đợt đã kết thúc. Bạn vẫn muốn ghi nhận khoản đóng góp?",
                ButtonType.OK, ButtonType.CANCEL);
        dialog.setTitle("Xác nhận ghi nhận");
        dialog.setHeaderText(null);
        dialog.initOwner(owner());
        return dialog.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    @FXML
    private void onConfirmCancel() {
        NopTien giaoDich = tblLichSuNopTien.getSelectionModel().getSelectedItem();
        if (!hopLe(giaoDich)) return;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/thuphi/HuyPhieuDialog.fxml"));
            Parent view = loader.load();
            Map<String, Object> fields = loader.getNamespace();
            ((Label) fields.get("lblHuyMaBienLai")).setText("Hủy giao dịch " + giaoDich.getMaBienLai());
            ((Label) fields.get("lblHuyThongTinPhieu")).setText(tenKhoanThu(giaoDich.getKhoanThuId()) + " · "
                    + dinhDangTien.format(giaoDich.getSoTienNop()) + " VNĐ");
            TextArea lyDo = (TextArea) fields.get("txtLyDoHuy");
            lyDo.setText(txtLyDoHuy.getText());
            Stage dialog = new Stage();
            dialog.initModality(Modality.WINDOW_MODAL);
            dialog.initOwner(owner());
            dialog.setTitle("Hủy giao dịch nộp tiền");
            dialog.setScene(new Scene(view));
            ((Button) fields.get("btnCloseCancel")).setOnAction(e -> dialog.close());
            ((Button) fields.get("btnConfirmCancel")).setOnAction(e -> {
                try {
                    service.cancelPayment(giaoDich.getId(), lyDo.getText(), SessionManager.getCurrentUserId());
                } catch (SQLException | RuntimeException ex) {
                    Label loi = (Label) fields.get("lblFormError");
                    loi.setText(ex.getMessage());
                    loi.setVisible(true);
                    loi.setManaged(true);
                    return;
                }
                dialog.close();
                lamMoiSauGhi(giaoDich.getId(), "Đã hủy " + giaoDich.getMaBienLai());
            });
            dialog.show();
        } catch (IOException e) {
            baoLoi("Không thể mở hộp thoại hủy giao dịch", e);
        }
    }

    @FXML
    private void onClearCancel() {
        tblLichSuNopTien.getSelectionModel().clearSelection();
        txtLyDoHuy.clear();
    }

    private void capNhatBienLaiChon(NopTien giaoDich) {
        boolean hopLe = hopLe(giaoDich);
        btnConfirmCancel.setDisable(!hopLe);
        btnPrintBienLai.setDisable(!hopLe);
        btnExportBienLaiExcel.setDisable(!hopLe);
        txtLyDoHuy.setDisable(!hopLe);
        lblHuyMaBienLai.setText(hopLe ? giaoDich.getMaBienLai() : "Chọn biên lai hợp lệ để hủy");
    }

    private void lamMoiSauGhi(int id, String thongBao) {
        txtSoTienNop.clear();
        try {
            napLichSuHo(id);
            lblLichSuFooter.setText(thongBao);
        } catch (SQLException e) {
            tblLichSuNopTien.getItems().clear();
            cbPhieuThuOrKhoanThu.getItems().clear();
            cbPhieuThuOrKhoanThu.setValue(null);
            btnGhiNhanNop.setDisable(true);
            baoLoi(thongBao + ". Không tải lại được lịch sử", e);
        }
    }

    @FXML
    private void onExportBienLaiExcel() {
        NopTien giaoDich = tblLichSuNopTien.getSelectionModel().getSelectedItem();
        if (!hopLe(giaoDich)) return;
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Xuất biên lai");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel (.xlsx)", "*.xlsx"));
        chooser.setInitialFileName(giaoDich.getMaBienLai() + ".xlsx");
        File file = chooser.showSaveDialog(owner());
        if (file == null) return;
        try {
            if (!service.xuatBienLai(giaoDich.getId(), file)) {
                throw new IllegalStateException("Kiểm tra thư mục đích và quyền ghi tệp.");
            }
            lblLichSuFooter.setText("Đã xuất " + file.getName());
        } catch (SQLException | RuntimeException e) {
            baoLoi("Không thể xuất biên lai", e);
        }
    }

    @FXML
    private void onPrintBienLai() {
        NopTien giaoDich = tblLichSuNopTien.getSelectionModel().getSelectedItem();
        if (!hopLe(giaoDich)) return;
        try {
            List<List<String>> noiDung = service.getNoiDungBienLai(giaoDich.getId());
            PrinterJob job = PrinterJob.createPrinterJob();
            if (job == null) throw new IllegalStateException("Không tìm thấy máy in.");
            if (!job.showPrintDialog(owner())) return;
            try {
                VBox trang = new VBox(9);
                trang.setPadding(new Insets(14));
                Label title = new Label("BIÊN LAI THU TIỀN");
                title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
                trang.getChildren().add(title);
                for (List<String> dong : noiDung) {
                    Label label = new Label(dong.get(0) + ": " + dong.get(1));
                    label.setWrapText(true);
                    trang.getChildren().add(label);
                }
                var khungIn = job.getJobSettings().getPageLayout();
                double rong = khungIn.getPrintableWidth();
                trang.setPrefWidth(rong);
                new Scene(trang);
                trang.applyCss();
                double cao = trang.prefHeight(rong);
                trang.resize(rong, cao);
                trang.layout();
                if (cao > khungIn.getPrintableHeight()) {
                    double tyLe = khungIn.getPrintableHeight() / cao;
                    trang.getTransforms().add(new Scale(tyLe, tyLe));
                }
                if (!job.printPage(trang) || !job.endJob()) {
                    throw new IllegalStateException("Máy in không nhận được biên lai.");
                }
            } catch (RuntimeException e) {
                job.cancelJob();
                throw e;
            }
        } catch (SQLException | RuntimeException e) {
            baoLoi("Không thể in biên lai", e);
        }
    }

    private void khoiTaoCongNo() {
        ganCot(colMaCanHoNo, CongNoItem::getMaCanHo);
        ganCot(colChuHoNo, CongNoItem::getTenChuHo);
        ganCot(colSoDienThoaiNo, CongNoItem::getSoDienThoai);
        ganCot(colKhoanThuNo, CongNoItem::getTenKhoanThu);
        ganCotDinhDang(colPhaiNopNo, CongNoItem::getSoTienPhaiNop, dinhDangTien::format);
        ganCotDinhDang(colDaNopNo, CongNoItem::getSoTienDaNop, dinhDangTien::format);
        ganCotDinhDang(colConThieuNo, CongNoItem::getSoTienConThieu, dinhDangTien::format);
        ganCot(colTrangThaiNo, item -> item.getSoTienDaNop().signum() == 0 ? CHUA_NOP : NOP_MOT_PHAN);
        ganCotDinhDang(colQuaHanNo, CongNoItem::getSoNgayQuaHan, ngay -> ngay == 0 ? "—" : ngay + " ngày");

        cbKyCongNo.setConverter(converter(this::thangNam));
        cbKhoanThuCongNo.setConverter(converter(KhoanThu::getTenKhoanThu));
        cbTrangThaiCongNo.getItems().setAll("Tất cả trạng thái", CHUA_NOP, NOP_MOT_PHAN);
        cbTrangThaiCongNo.getSelectionModel().selectFirst();
        btnXuatCongNo.setDisable(true);
        try {
            cbKyCongNo.getItems().setAll(service.getDanhSachKyThu().values());
            cbKyCongNo.getSelectionModel().selectFirst();
            KhoanThu tatCa = new KhoanThu();
            tatCa.setTenKhoanThu("Tất cả khoản bắt buộc");
            cbKhoanThuCongNo.getItems().add(tatCa);
            service.getDanhMucKhoanThu().values().stream().filter(kt -> "BAT_BUOC".equals(kt.getLoaiKhoanThu()))
                    .forEach(kt -> cbKhoanThuCongNo.getItems().add(kt));
            cbKhoanThuCongNo.getSelectionModel().selectFirst();
            cbKyCongNo.valueProperty().addListener((p, cu, moi) -> onLamMoiCongNo());
            cbKhoanThuCongNo.valueProperty().addListener((p, cu, moi) -> onLamMoiCongNo());
            cbTrangThaiCongNo.valueProperty().addListener((p, cu, moi) -> onLamMoiCongNo());
            hienThiCongNo();
        } catch (SQLException | RuntimeException e) {
            hienThiKetQuaCongNo(null, List.of());
            baoLoi("Không tải được công nợ", e);
        }
    }

    @FXML
    private void onLamMoiCongNo() {
        try {
            hienThiCongNo();
        } catch (SQLException | RuntimeException e) {
            hienThiKetQuaCongNo(null, List.of());
            baoLoi("Không tải được công nợ", e);
        }
    }

    private void hienThiCongNo() throws SQLException {
        KyThu ky = cbKyCongNo.getValue();
        if (ky == null) {
            hienThiKetQuaCongNo(null, List.of());
            return;
        }
        KhoanThu khoanThu = cbKhoanThuCongNo.getValue();
        Integer khoanThuId = khoanThu == null || khoanThu.getId() == 0 ? null : khoanThu.getId();
        String luaChon = cbTrangThaiCongNo.getValue();
        String trangThai = CHUA_NOP.equals(luaChon) ? "CHUA_NOP"
                : NOP_MOT_PHAN.equals(luaChon) ? "NOP_MOT_PHAN" : null;
        hienThiKetQuaCongNo(ky, service.getCongNo(ky.getId(), khoanThuId, txtMaCanHoCongNo.getText(), trangThai));
    }

    private void hienThiKetQuaCongNo(KyThu ky, List<CongNoItem> rows) {
        tblCongNo.getItems().setAll(rows);
        Set<String> soHoNo = rows.stream().map(CongNoItem::getMaCanHo).collect(Collectors.toSet());
        long soHoNopMotPhan = rows.stream().filter(item -> item.getSoTienDaNop().signum() > 0)
                .map(CongNoItem::getMaCanHo).distinct().count();
        BigDecimal tong = rows.stream().map(CongNoItem::getSoTienConThieu)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        lblSoHoNo.setText(soHoNo.size() + " hộ");
        lblTongTienNo.setText(dinhDangTien.format(tong) + " VNĐ");
        lblHoNopMotPhan.setText(soHoNopMotPhan + " hộ");
        lblHoChuaNop.setText((soHoNo.size() - soHoNopMotPhan) + " hộ");
        lblTieuDeCongNo.setText(ky == null ? "Danh sách công nợ bắt buộc" : "Công nợ kỳ " + thangNam(ky));
        lblHanCongNo.setText(ky == null ? "" : "Hạn nộp: " + NGAY.format(ky.getHanNop()));
        lblFooterCongNo.setText(rows.size() + " phiếu thu còn thiếu của " + soHoNo.size() + " căn hộ");
        tblCongNo.setPlaceholder(new Label(ky == null ? "Chưa có kỳ thu để xem công nợ."
                : "Không có công nợ khớp kỳ thu và bộ lọc đã chọn."));
        btnLamMoiCongNo.setDisable(ky == null);
        btnXuatCongNo.setDisable(rows.isEmpty());
    }

    @FXML
    private void onXuatCongNo() {
        KyThu ky = cbKyCongNo.getValue();
        if (ky == null) return;
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Xuất danh sách công nợ");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel (.xlsx)", "*.xlsx"));
        chooser.setInitialFileName("Cong-no-%04d-%02d.xlsx".formatted(ky.getNam(), ky.getThang()));
        File file = chooser.showSaveDialog(owner());
        if (file == null) return;
        try {
            hienThiCongNo();
            List<CongNoItem> rows = List.copyOf(tblCongNo.getItems());
            if (rows.isEmpty()) return;
            if (!service.xuatExcelCongNo(ky, rows, file)) {
                throw new IllegalStateException("Kiểm tra thư mục đích và quyền ghi tệp.");
            }
            lblFooterCongNo.setText("Đã xuất " + rows.size() + " phiếu thu vào " + file.getName());
        } catch (SQLException | RuntimeException e) {
            baoLoi("Không thể xuất công nợ", e);
        }
    }

    private String tenLuaChon(Object item) {
        if (item instanceof PhieuThu phieu) {
            KyThu ky = danhSachKy.get(phieu.getKyThuId());
            String thang = ky == null ? "" : " · " + thangNam(ky);
            return tenKhoanThu(phieu.getKhoanThuId()) + thang;
        }
        KhoanThu khoan = (KhoanThu) item;
        return khoan.getTenKhoanThu() + (daHetHan(khoan, dpNgayNop.getValue()) ? " · Đã kết thúc" : " · Tự nguyện");
    }

    private boolean daHetHan(KhoanThu khoan, LocalDate ngay) {
        return ngay != null && khoan.getNgayKetThuc() != null && ngay.isAfter(khoan.getNgayKetThuc());
    }

    private String tenHo(HoKhau ho) {
        return ho.getMaCanHo() + " · " + ho.getTenChuHo() + (ho.isDangO() ? "" : " · Đã ngừng sử dụng");
    }

    private String tenKhoanThu(int id) {
        KhoanThu kt = danhMuc.get(id);
        return kt == null ? "Khoản thu " + id : kt.getTenKhoanThu();
    }

    private String thangNam(KyThu ky) { return YearMonth.of(ky.getNam(), ky.getThang()).format(THANG_NAM); }
    private boolean hopLe(NopTien n) { return n != null && ThuPhiService.HOP_LE.equals(n.getTrangThai()); }

    private String chuanHoaTimKiem(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').strip();
    }

    private LocalDate docNgayNop() {
        try {
            return LocalDate.parse(dpNgayNop.getEditor().getText().strip(), NGAY);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Nhập ngày nộp theo định dạng dd/MM/yyyy.");
        }
    }

    private BigDecimal docSoTien() {
        String text = txtSoTienNop.getText().strip();
        if (text.matches("[0-9]{1,3}(\\.[0-9]{3})+(,[0-9]{1,2})?")) {
            text = text.replace(".", "");
        } else if (!text.matches("[0-9]+([,.][0-9]{1,2})?")) {
            throw new IllegalArgumentException("Nhập số tiền hợp lệ, ví dụ 100000 hoặc 100.000.");
        }
        return new BigDecimal(text.replace(',', '.'));
    }

    private <T> StringConverter<T> converter(Function<T, String> ten) {
        return new StringConverter<>() {
            @Override public String toString(T item) { return item == null ? "" : ten.apply(item); }
            @Override public T fromString(String text) { throw new UnsupportedOperationException(); }
        };
    }

    private <S, T> void ganCot(TableColumn<S, T> cot, Function<S, T> giaTri) {
        cot.setCellValueFactory(row -> new ReadOnlyObjectWrapper<>(giaTri.apply(row.getValue())));
    }

    private <S, T> void ganCotDinhDang(TableColumn<S, T> cot, Function<S, T> giaTri, Function<T, String> dinhDang) {
        ganCot(cot, giaTri);
        cot.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : dinhDang.apply(item));
            }
        });
    }

    private Window owner() {
        Node control = tblCongNo == null ? tblLichSuNopTien : tblCongNo;
        return control.getScene() == null ? null : control.getScene().getWindow();
    }

    private void baoLoi(String title, Exception e) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        if (owner() != null) alert.initOwner(owner());
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(e.getMessage());
        alert.show();
    }
}
