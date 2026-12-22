package models;

import java.math.BigDecimal;

public class CongNoItem {
    private String maCanHo;
    private String tenChuHo;
    private String soDienThoai;
    private String tenKhoanThu;
    private BigDecimal soTienPhaiNop;
    private BigDecimal soTienDaNop;
    private BigDecimal soTienConThieu;
    private long soNgayQuaHan;

    public CongNoItem() {}

    public CongNoItem(String maCanHo, String tenChuHo, String soDienThoai, String tenKhoanThu,
                      BigDecimal soTienPhaiNop, BigDecimal soTienDaNop,
                      BigDecimal soTienConThieu, long soNgayQuaHan) {
        this.maCanHo = maCanHo;
        this.tenChuHo = tenChuHo;
        this.soDienThoai = soDienThoai;
        this.tenKhoanThu = tenKhoanThu;
        this.soTienPhaiNop = soTienPhaiNop;
        this.soTienDaNop = soTienDaNop;
        this.soTienConThieu = soTienConThieu;
        this.soNgayQuaHan = soNgayQuaHan;
    }

    public String getMaCanHo() { return maCanHo; }
    public void setMaCanHo(String maCanHo) { this.maCanHo = maCanHo; }
    public String getTenChuHo() { return tenChuHo; }
    public void setTenChuHo(String tenChuHo) { this.tenChuHo = tenChuHo; }
    public String getSoDienThoai() { return soDienThoai; }
    public void setSoDienThoai(String soDienThoai) { this.soDienThoai = soDienThoai; }
    public String getTenKhoanThu() { return tenKhoanThu; }
    public void setTenKhoanThu(String tenKhoanThu) { this.tenKhoanThu = tenKhoanThu; }
    public BigDecimal getSoTienPhaiNop() { return soTienPhaiNop; }
    public void setSoTienPhaiNop(BigDecimal soTienPhaiNop) { this.soTienPhaiNop = soTienPhaiNop; }
    public BigDecimal getSoTienDaNop() { return soTienDaNop; }
    public void setSoTienDaNop(BigDecimal soTienDaNop) { this.soTienDaNop = soTienDaNop; }
    public BigDecimal getSoTienConThieu() { return soTienConThieu; }
    public void setSoTienConThieu(BigDecimal soTienConThieu) { this.soTienConThieu = soTienConThieu; }
    public long getSoNgayQuaHan() { return soNgayQuaHan; }
    public void setSoNgayQuaHan(long soNgayQuaHan) { this.soNgayQuaHan = soNgayQuaHan; }
}
