package vn.edu.hcmunre.inventory.inventory;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DocumentCreationKeys {
    public record Entry(byte[] requestHash,long documentId) {}
    private final JdbcTemplate jdbc;
    public DocumentCreationKeys(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public Entry find(long user,DocumentRepository.Kind kind,byte[] key) {
        var rows=jdbc.query("SELECT ma_bam_noi_dung,phieu_id FROM phieu_kho WHERE nguoi_tao=? AND loai_phieu=? AND ma_bam_khoa=?",
                (r,n)->new Entry(r.getBytes(1),r.getLong(2)),user,kind.databaseType,key);
        return rows.isEmpty()?null:rows.getFirst();
    }
    public void insert(long user,DocumentRepository.Kind kind,byte[] key,byte[] fingerprint,long document) {
        int saved=jdbc.update("UPDATE phieu_kho SET ma_bam_khoa=?,ma_bam_noi_dung=?,thoi_diem_gan_khoa=SYSUTCDATETIME() WHERE phieu_id=? AND loai_phieu=? AND nguoi_tao=? AND ma_bam_khoa IS NULL",key,fingerprint,document,kind.databaseType,user);
        if(saved!=1) throw new IllegalStateException("Cannot attach the creation key to its document.");
    }
}
