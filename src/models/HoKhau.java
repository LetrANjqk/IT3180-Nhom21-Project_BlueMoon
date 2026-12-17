package models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class HoKhau {
    private int id;
    private String maCanHo;
    private String tenChuHo;
    private BigDecimal dienTich;
    private String soDienThoai;
    private LocalDate ngayLap;
    private String trangThai;
    private LocalDateTime updatedAt;
    private int soNhanKhau;
    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
    public HoKhau() {}

    public HoKhau(int id, String maCanHo, String tenChuHo, BigDecimal dienTich,
                  String soDienThoai, LocalDate ngayLap, String trangThai, LocalDateTime updatedAt) {
        this.id = id;
        this.maCanHo = maCanHo;
        this.tenChuHo = tenChuHo;
        this.dienTich = dienTich;
        this.soDienThoai = soDienThoai;
        this.ngayLap = ngayLap;
        this.trangThai = trangThai;
        this.updatedAt = updatedAt;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getMaCanHo() { return maCanHo; }
    public void setMaCanHo(String maCanHo) { this.maCanHo = maCanHo; }
    public String getTenChuHo() { return tenChuHo; }
    public void setTenChuHo(String tenChuHo) { this.tenChuHo = tenChuHo; }
    public BigDecimal getDienTich() { return dienTich; }
    public void setDienTich(BigDecimal dienTich) { this.dienTich = dienTich; }
    public String getSoDienThoai() { return soDienThoai; }
    public void setSoDienThoai(String soDienThoai) { this.soDienThoai = soDienThoai; }
    public LocalDate getNgayLap() { return ngayLap; }
    public void setNgayLap(LocalDate ngayLap) { this.ngayLap = ngayLap; }
    public String getTrangThai() { return trangThai; }
    public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public int getSoNhanKhau() { return soNhanKhau; }
    public void setSoNhanKhau(int soNhanKhau) { this.soNhanKhau = soNhanKhau; }

    public boolean isDangO() {
        return "DANG_O".equalsIgnoreCase(this.trangThai);
    }

    public String toAuditJson() {
        return String.format(
                "{\"id\":%d,\"ma_can_ho\":\"%s\",\"ten_chu_ho\":\"%s\",\"dien_tich\":%s,"
                        + "\"so_dien_thoai\":%s,\"ngay_lap\":%s,\"trang_thai\":\"%s\"}",
                id,
                escapeJson(maCanHo),
                escapeJson(tenChuHo),
                dienTich != null ? dienTich.toPlainString() : "0",
                soDienThoai != null ? "\"" + escapeJson(soDienThoai) + "\"" : "null",
                ngayLap != null ? "\"" + ngayLap + "\"" : "null",
                escapeJson(trangThai)
        );
    }
}
