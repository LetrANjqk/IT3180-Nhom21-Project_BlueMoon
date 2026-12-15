package models;

import java.math.BigDecimal;

public class PhieuThu {
    private int id;
    private int kyThuId;
    private int hoKhauId;
    private int khoanThuId;
    private BigDecimal donGiaApDung;
    private BigDecimal dienTichApDung;
    private BigDecimal soTienPhaiNop;
    private BigDecimal soTienDaNop;
    private String trangThai;

    public PhieuThu() {}

    public PhieuThu(int id, int kyThuId, int hoKhauId, int khoanThuId,
                    BigDecimal donGiaApDung, BigDecimal dienTichApDung,
                    BigDecimal soTienPhaiNop, BigDecimal soTienDaNop, String trangThai) {
        this.id = id;
        this.kyThuId = kyThuId;
        this.hoKhauId = hoKhauId;
        this.khoanThuId = khoanThuId;
        this.donGiaApDung = donGiaApDung;
        this.dienTichApDung = dienTichApDung;
        this.soTienPhaiNop = soTienPhaiNop;
        this.soTienDaNop = soTienDaNop;
        this.trangThai = trangThai;
    }

    public BigDecimal getSoTienConThieu() {
        BigDecimal phaiNop = (soTienPhaiNop != null) ? soTienPhaiNop : BigDecimal.ZERO;
        BigDecimal daNop = (soTienDaNop != null) ? soTienDaNop : BigDecimal.ZERO;
        BigDecimal conThieu = phaiNop.subtract(daNop);
        return conThieu.compareTo(BigDecimal.ZERO) > 0 ? conThieu : BigDecimal.ZERO;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getKyThuId() { return kyThuId; }
    public void setKyThuId(int kyThuId) { this.kyThuId = kyThuId; }
    public int getHoKhauId() { return hoKhauId; }
    public void setHoKhauId(int hoKhauId) { this.hoKhauId = hoKhauId; }
    public int getKhoanThuId() { return khoanThuId; }
    public void setKhoanThuId(int khoanThuId) { this.khoanThuId = khoanThuId; }
    public BigDecimal getDonGiaApDung() { return donGiaApDung; }
    public void setDonGiaApDung(BigDecimal donGiaApDung) { this.donGiaApDung = donGiaApDung; }
    public BigDecimal getDienTichApDung() { return dienTichApDung; }
    public void setDienTichApDung(BigDecimal dienTichApDung) { this.dienTichApDung = dienTichApDung; }
    public BigDecimal getSoTienPhaiNop() { return soTienPhaiNop; }
    public void setSoTienPhaiNop(BigDecimal soTienPhaiNop) { this.soTienPhaiNop = soTienPhaiNop; }
    public BigDecimal getSoTienDaNop() { return soTienDaNop; }
    public void setSoTienDaNop(BigDecimal soTienDaNop) { this.soTienDaNop = soTienDaNop; }
    public String getTrangThai() { return trangThai; }
    public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
}