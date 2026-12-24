package models;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class NhanKhau {
    private int id;
    private int hoKhauId;
    private String hoTen;
    private LocalDate ngaySinh;
    private String gioiTinh;
    private String cccd;
    private String quanHeChuHo;
    private String ngheNghiep;
    private String trangThai;
    private LocalDateTime updatedAt;
    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
    public NhanKhau() {}

    public NhanKhau(int id, int hoKhauId, String hoTen, LocalDate ngaySinh, String gioiTinh,
                    String cccd, String quanHeChuHo, String ngheNghiep,
                    String trangThai, LocalDateTime updatedAt) {
        this.id = id;
        this.hoKhauId = hoKhauId;
        this.hoTen = hoTen;
        this.ngaySinh = ngaySinh;
        this.gioiTinh = gioiTinh;
        this.cccd = cccd;
        this.quanHeChuHo = quanHeChuHo;
        this.ngheNghiep = ngheNghiep;
        this.trangThai = trangThai;
        this.updatedAt = updatedAt;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getHoKhauId() { return hoKhauId; }
    public void setHoKhauId(int hoKhauId) { this.hoKhauId = hoKhauId; }
    public String getHoTen() { return hoTen; }
    public void setHoTen(String hoTen) { this.hoTen = hoTen; }
    public LocalDate getNgaySinh() { return ngaySinh; }
    public void setNgaySinh(LocalDate ngaySinh) { this.ngaySinh = ngaySinh; }
    public String getGioiTinh() { return gioiTinh; }
    public void setGioiTinh(String gioiTinh) { this.gioiTinh = gioiTinh; }
    public String getCccd() { return cccd; }
    public void setCccd(String cccd) { this.cccd = cccd; }
    public String getQuanHeChuHo() { return quanHeChuHo; }
    public void setQuanHeChuHo(String quanHeChuHo) { this.quanHeChuHo = quanHeChuHo; }
    public String getNgheNghiep() { return ngheNghiep; }
    public void setNgheNghiep(String ngheNghiep) { this.ngheNghiep = ngheNghiep; }
    public String getTrangThai() { return trangThai; }
    public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public boolean isDangCuTru() {
        return this.trangThai != null && !"KHONG_CON_CU_TRU".equalsIgnoreCase(this.trangThai);
    }


    public boolean isChuHo() {
        return this.quanHeChuHo != null
                && "Chủ hộ".equalsIgnoreCase(this.quanHeChuHo.trim())
                && isDangCuTru();
    }

    public String toAuditJson() {
        String maskedCccd = (cccd != null && cccd.length() == 12)
                ? "\"" + cccd.substring(0, 3) + "******" + cccd.substring(9) + "\""
                : "null";
        return String.format(
                "{\"id\":%d,\"ho_khau_id\":%d,\"ho_ten\":\"%s\",\"ngay_sinh\":%s,"
                        + "\"gioi_tinh\":\"%s\",\"cccd\":%s,\"quan_he\":\"%s\",\"trang_thai\":\"%s\"}",
                id, hoKhauId,
                escapeJson(hoTen),
                ngaySinh != null ? "\"" + ngaySinh + "\"" : "null",
                escapeJson(gioiTinh),
                maskedCccd,
                escapeJson(quanHeChuHo),
                escapeJson(trangThai)
        );
    }



}
