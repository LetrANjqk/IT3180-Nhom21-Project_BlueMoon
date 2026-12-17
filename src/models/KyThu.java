package models;

import java.time.LocalDate;

public class KyThu {
    private int id;
    private int thang;
    private int nam;
    private LocalDate hanNop;
    private LocalDate ngayLap;
    private int nguoiLapId;
    private String ghiChu;

    public KyThu() {}

    public KyThu(int id, int thang, int nam, LocalDate hanNop,
                 LocalDate ngayLap, int nguoiLapId, String ghiChu) {
        this.id = id;
        this.thang = thang;
        this.nam = nam;
        this.hanNop = hanNop;
        this.ngayLap = ngayLap;
        this.nguoiLapId = nguoiLapId;
        this.ghiChu = ghiChu;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getThang() { return thang; }
    public void setThang(int thang) { this.thang = thang; }
    public int getNam() { return nam; }
    public void setNam(int nam) { this.nam = nam; }
    public LocalDate getHanNop() { return hanNop; }
    public void setHanNop(LocalDate hanNop) { this.hanNop = hanNop; }
    public LocalDate getNgayLap() { return ngayLap; }
    public void setNgayLap(LocalDate ngayLap) { this.ngayLap = ngayLap; }
    public int getNguoiLapId() { return nguoiLapId; }
    public void setNguoiLapId(int nguoiLapId) { this.nguoiLapId = nguoiLapId; }
    public String getGhiChu() { return ghiChu; }
    public void setGhiChu(String ghiChu) { this.ghiChu = ghiChu; }
}