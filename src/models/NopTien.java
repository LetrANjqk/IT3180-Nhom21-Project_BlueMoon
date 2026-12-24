package models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class NopTien {
    private int id;
    private String maBienLai;
    private Integer phieuThuId;
    private int hoKhauId;
    private int khoanThuId;
    private String nguoiNop;
    private BigDecimal soTienNop;
    private LocalDate ngayNop;
    private String hinhThuc;
    private int nguoiThuId;
    private String trangThai;
    private String lyDoDieuChinh;
    private LocalDateTime createdAt;

    public NopTien() {}

    public NopTien(int id, String maBienLai, Integer phieuThuId, int hoKhauId,
                   int khoanThuId, String nguoiNop, BigDecimal soTienNop,
                   LocalDate ngayNop, String hinhThuc, int nguoiThuId,
                   String trangThai, String lyDoDieuChinh, LocalDateTime createdAt) {
        this.id = id;
        this.maBienLai = maBienLai;
        this.phieuThuId = phieuThuId;
        this.hoKhauId = hoKhauId;
        this.khoanThuId = khoanThuId;
        this.nguoiNop = nguoiNop;
        this.soTienNop = soTienNop;
        this.ngayNop = ngayNop;
        this.hinhThuc = hinhThuc;
        this.nguoiThuId = nguoiThuId;
        this.trangThai = trangThai;
        this.lyDoDieuChinh = lyDoDieuChinh;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getMaBienLai() { return maBienLai; }
    public void setMaBienLai(String maBienLai) { this.maBienLai = maBienLai; }
    public Integer getPhieuThuId() { return phieuThuId; }
    public void setPhieuThuId(Integer phieuThuId) { this.phieuThuId = phieuThuId; }
    public int getHoKhauId() { return hoKhauId; }
    public void setHoKhauId(int hoKhauId) { this.hoKhauId = hoKhauId; }
    public int getKhoanThuId() { return khoanThuId; }
    public void setKhoanThuId(int khoanThuId) { this.khoanThuId = khoanThuId; }
    public String getNguoiNop() { return nguoiNop; }
    public void setNguoiNop(String nguoiNop) { this.nguoiNop = nguoiNop; }
    public BigDecimal getSoTienNop() { return soTienNop; }
    public void setSoTienNop(BigDecimal soTienNop) { this.soTienNop = soTienNop; }
    public LocalDate getNgayNop() { return ngayNop; }
    public void setNgayNop(LocalDate ngayNop) { this.ngayNop = ngayNop; }
    public String getHinhThuc() { return hinhThuc; }
    public void setHinhThuc(String hinhThuc) { this.hinhThuc = hinhThuc; }
    public int getNguoiThuId() { return nguoiThuId; }
    public void setNguoiThuId(int nguoiThuId) { this.nguoiThuId = nguoiThuId; }
    public String getTrangThai() { return trangThai; }
    public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
    public String getLyDoDieuChinh() { return lyDoDieuChinh; }
    public void setLyDoDieuChinh(String lyDoDieuChinh) { this.lyDoDieuChinh = lyDoDieuChinh; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}