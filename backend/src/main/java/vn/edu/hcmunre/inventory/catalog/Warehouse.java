package vn.edu.hcmunre.inventory.catalog;

import jakarta.persistence.*;
import org.hibernate.annotations.Nationalized;

@Entity
@Table(name="kho")
public class Warehouse {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="kho_id")
    private Long id;
    @Nationalized @Column(name="ma_kho", nullable=false, length=40)
    private String code;
    @Nationalized @Column(name="ten_kho", nullable=false, length=150)
    private String name;
    @Column(name="dang_hoat_dong", nullable=false)
    private boolean active;
    @Version @Column(name="phien_ban", nullable=false)
    private Long version;
    protected Warehouse() {}
    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public boolean isActive() { return active; }
    public Long getVersion() { return version; }
    void update(String code, String name, boolean active) {
        this.code = code; this.name = name; this.active = active;
    }
}
