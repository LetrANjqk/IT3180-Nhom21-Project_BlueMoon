package models;

import java.math.BigDecimal;

public class ThongKeDong {
    private int khoanThuId;
    private String tenKhoanThu;
    private String loaiKhoanThu;
    private int soHoDaNop;
    private int tongSoHo;
    private BigDecimal tongPhaiThu;
    private BigDecimal tongDaThu;
    private BigDecimal tongConThieu;
    private double tyLeHoanThanh;

    public ThongKeDong() {
        this.tongPhaiThu = BigDecimal.ZERO;
        this.tongDaThu = BigDecimal.ZERO;
        this.tongConThieu = BigDecimal.ZERO;
    }

    public ThongKeDong(int khoanThuId, String tenKhoanThu, String loaiKhoanThu,
                       int soHoDaNop, int tongSoHo,
                       BigDecimal tongPhaiThu, BigDecimal tongDaThu,
                       BigDecimal tongConThieu, double tyLeHoanThanh) {
        this.khoanThuId = khoanThuId;
        this.tenKhoanThu = tenKhoanThu;
        this.loaiKhoanThu = loaiKhoanThu;
        this.soHoDaNop = soHoDaNop;
        this.tongSoHo = tongSoHo;
        this.tongPhaiThu = tongPhaiThu != null ? tongPhaiThu : BigDecimal.ZERO;
        this.tongDaThu = tongDaThu != null ? tongDaThu : BigDecimal.ZERO;
        this.tongConThieu = tongConThieu != null ? tongConThieu : BigDecimal.ZERO;
        this.tyLeHoanThanh = tyLeHoanThanh;
    }

    public int getKhoanThuId() { return khoanThuId; }
    public void setKhoanThuId(int khoanThuId) { this.khoanThuId = khoanThuId; }

    public String getTenKhoanThu() { return tenKhoanThu; }
    public void setTenKhoanThu(String tenKhoanThu) { this.tenKhoanThu = tenKhoanThu; }

    public String getLoaiKhoanThu() { return loaiKhoanThu; }
    public void setLoaiKhoanThu(String loaiKhoanThu) { this.loaiKhoanThu = loaiKhoanThu; }

    public int getSoHoDaNop() { return soHoDaNop; }
    public void setSoHoDaNop(int soHoDaNop) { this.soHoDaNop = soHoDaNop; }

    public int getTongSoHo() { return tongSoHo; }
    public void setTongSoHo(int tongSoHo) { this.tongSoHo = tongSoHo; }

    public BigDecimal getTongPhaiThu() { return tongPhaiThu; }
    public void setTongPhaiThu(BigDecimal tongPhaiThu) {
        this.tongPhaiThu = tongPhaiThu != null ? tongPhaiThu : BigDecimal.ZERO;
    }

    public BigDecimal getTongDaThu() { return tongDaThu; }
    public void setTongDaThu(BigDecimal tongDaThu) {
        this.tongDaThu = tongDaThu != null ? tongDaThu : BigDecimal.ZERO;
    }

    public BigDecimal getTongConThieu() { return tongConThieu; }
    public void setTongConThieu(BigDecimal tongConThieu) {
        this.tongConThieu = tongConThieu != null ? tongConThieu : BigDecimal.ZERO;
    }

    public double getTyLeHoanThanh() { return tyLeHoanThanh; }
    public void setTyLeHoanThanh(double tyLeHoanThanh) { this.tyLeHoanThanh = tyLeHoanThanh; }

    public boolean isTuNguyen() {
        return "TU_NGUYEN".equalsIgnoreCase(loaiKhoanThu);
    }
}