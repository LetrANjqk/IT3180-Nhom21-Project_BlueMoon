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
}