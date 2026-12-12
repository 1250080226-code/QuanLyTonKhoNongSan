package vn.edu.hcmunre.inventory.catalog;

import jakarta.persistence.*;

@MappedSuperclass
abstract class CatalogEntry {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="entry_id")
    Long id;
    @Column(name="dang_hoat_dong", nullable=false) boolean active = true;
    @Version @Column(name="phien_ban", nullable=false) Long version;
    abstract String code();
    abstract String name();
}
