package models;

import java.time.LocalDateTime;

public class AuditLog {
    private long id;
    private int userId;
    private String hanhDong;
    private String doiTuong;
    private Integer doiTuongId;
    private String giaTriTruoc;
    private String giaTriSau;
    private String lyDo;
    private LocalDateTime thoiGian;

    public AuditLog() {}

    public AuditLog(long id, int userId, String hanhDong, String doiTuong,
                    Integer doiTuongId, String giaTriTruoc, String giaTriSau,
                    String lyDo, LocalDateTime thoiGian) {
        this.id = id;
        this.userId = userId;
        this.hanhDong = hanhDong;
        this.doiTuong = doiTuong;
        this.doiTuongId = doiTuongId;
        this.giaTriTruoc = giaTriTruoc;
        this.giaTriSau = giaTriSau;
        this.lyDo = lyDo;
        this.thoiGian = thoiGian;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    public String getHanhDong() { return hanhDong; }
    public void setHanhDong(String hanhDong) { this.hanhDong = hanhDong; }
    public String getDoiTuong() { return doiTuong; }
    public void setDoiTuong(String doiTuong) { this.doiTuong = doiTuong; }
    public Integer getDoiTuongId() { return doiTuongId; }
    public void setDoiTuongId(Integer doiTuongId) { this.doiTuongId = doiTuongId; }
    public String getGiaTriTruoc() { return giaTriTruoc; }
    public void setGiaTriTruoc(String giaTriTruoc) { this.giaTriTruoc = giaTriTruoc; }
    public String getGiaTriSau() { return giaTriSau; }
    public void setGiaTriSau(String giaTriSau) { this.giaTriSau = giaTriSau; }
    public String getLyDo() { return lyDo; }
    public void setLyDo(String lyDo) { this.lyDo = lyDo; }
    public LocalDateTime getThoiGian() { return thoiGian; }
    public void setThoiGian(LocalDateTime thoiGian) { this.thoiGian = thoiGian; }
}