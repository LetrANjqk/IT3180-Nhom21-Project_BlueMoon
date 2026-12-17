package models;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class BienDongNhanKhau {
    private int id;
    private int nhanKhauId;
    private int hoKhauId;
    private String loaiBienDong;
    private LocalDate tuNgay;
    private LocalDate denNgay;
    private String noiDenDi;
    private String lyDo;
    private int nguoiGhiNhanId;
    private LocalDateTime createdAt;
    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
    public BienDongNhanKhau() {}

    public BienDongNhanKhau(int id, int nhanKhauId, int hoKhauId, String loaiBienDong,
                            LocalDate tuNgay, LocalDate denNgay, String noiDenDi,
                            String lyDo, int nguoiGhiNhanId, LocalDateTime createdAt) {
        this.id = id;
        this.nhanKhauId = nhanKhauId;
        this.hoKhauId = hoKhauId;
        this.loaiBienDong = loaiBienDong;
        this.tuNgay = tuNgay;
        this.denNgay = denNgay;
        this.noiDenDi = noiDenDi;
        this.lyDo = lyDo;
        this.nguoiGhiNhanId = nguoiGhiNhanId;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getNhanKhauId() { return nhanKhauId; }
    public void setNhanKhauId(int nhanKhauId) { this.nhanKhauId = nhanKhauId; }
    public int getHoKhauId() { return hoKhauId; }
    public void setHoKhauId(int hoKhauId) { this.hoKhauId = hoKhauId; }
    public String getLoaiBienDong() { return loaiBienDong; }
    public void setLoaiBienDong(String loaiBienDong) { this.loaiBienDong = loaiBienDong; }
    public LocalDate getTuNgay() { return tuNgay; }
    public void setTuNgay(LocalDate tuNgay) { this.tuNgay = tuNgay; }
    public LocalDate getDenNgay() { return denNgay; }
    public void setDenNgay(LocalDate denNgay) { this.denNgay = denNgay; }
    public String getNoiDenDi() { return noiDenDi; }
    public void setNoiDenDi(String noiDenDi) { this.noiDenDi = noiDenDi; }
    public String getLyDo() { return lyDo; }
    public void setLyDo(String lyDo) { this.lyDo = lyDo; }
    public int getNguoiGhiNhanId() { return nguoiGhiNhanId; }
    public void setNguoiGhiNhanId(int nguoiGhiNhanId) { this.nguoiGhiNhanId = nguoiGhiNhanId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public boolean isNgayHopLe() {
        return tuNgay != null && (denNgay == null || !denNgay.isBefore(tuNgay));
    }

    public String toAuditJson() {
        return String.format(
                "{\"id\":%d,\"nhan_khau_id\":%d,\"ho_khau_id\":%d,\"loai_bien_dong\":\"%s\","
                        + "\"tu_ngay\":%s,\"den_ngay\":%s,\"noi_den_di\":%s,\"ly_do\":%s,\"nguoi_ghi_nhan_id\":%d}",
                id, nhanKhauId, hoKhauId,
                escapeJson(loaiBienDong),
                tuNgay != null ? "\"" + tuNgay + "\"" : "null",
                denNgay != null ? "\"" + denNgay + "\"" : "null",
                noiDenDi != null ? "\"" + escapeJson(noiDenDi) + "\"" : "null",
                lyDo != null ? "\"" + escapeJson(lyDo) + "\"" : "null",
                nguoiGhiNhanId
        );
    }
}
