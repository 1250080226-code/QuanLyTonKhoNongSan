package vn.edu.hcmunre.inventory.catalog;

import jakarta.persistence.*;
import java.math.BigDecimal;
import org.hibernate.annotations.Nationalized;

public final class CatalogModels {
    private CatalogModels() {}
    @MappedSuperclass
    public abstract static class NamedEntry extends CatalogEntry {
        @Nationalized @Column(name="entry_code", nullable=false, length=40) String code;
        @Nationalized @Column(name="entry_name", nullable=false, length=200) String name;
        @Override String code() { return code; }
        @Override String name() { return name; }
    }
    @Entity(name="Category") @Table(name="nhom_hang")
    @AttributeOverrides({@AttributeOverride(name="id", column=@Column(name="nhom_hang_id")),
        @AttributeOverride(name="code", column=@Column(name="ma_nhom_hang", nullable=false, length=40)),
        @AttributeOverride(name="name", column=@Column(name="ten_nhom_hang", nullable=false, length=150))})
    public static class Category extends NamedEntry {}

    @Entity(name="Unit") @Table(name="don_vi_tinh")
    @AttributeOverrides({@AttributeOverride(name="id", column=@Column(name="don_vi_id")),
        @AttributeOverride(name="code", column=@Column(name="ma_don_vi", nullable=false, length=20)),
        @AttributeOverride(name="name", column=@Column(name="ten_don_vi", nullable=false, length=100))})
    public static class Unit extends NamedEntry {
        @Column(name="so_chu_so_thap_phan", nullable=false, columnDefinition="tinyint") Short decimalPlaces;
    }
    @Entity(name="Product") @Table(name="san_pham")
    @AttributeOverrides({@AttributeOverride(name="id", column=@Column(name="san_pham_id")),
        @AttributeOverride(name="code", column=@Column(name="ma_san_pham", nullable=false, length=40)),
        @AttributeOverride(name="name", column=@Column(name="ten_san_pham", nullable=false, length=200))})
    public static class Product extends NamedEntry {
        @Column(name="nhom_hang_id", nullable=false) Long categoryId;
        @Column(name="don_vi_id", nullable=false) Long unitId;
        @Column(name="nguyen_tac_xuat", nullable=false, length=4) String issueStrategy;
        @Column(name="ton_toi_thieu", nullable=false, precision=19, scale=3) BigDecimal safetyStock;
        @Nationalized @Column(name="ghi_chu_bao_quan", length=500) String storageNote;
        @Column(name="nhiet_do_bao_quan_toi_thieu",precision=4,scale=1) BigDecimal storageTemperatureMin;
        @Column(name="nhiet_do_bao_quan_toi_da",precision=4,scale=1) BigDecimal storageTemperatureMax;
        @Column(name="co_anh", nullable=false) boolean hasImage;
        @Column(name="phien_ban_anh", nullable=false) Long imageVersion = 0L;
        @Column(name="cong_khai", nullable=false) boolean published;
        @Nationalized @Column(name="mo_ta_cong_khai", length=1000) String publicDescription;
        @Nationalized @Column(name="quy_cach_dong_goi", length=500) String packagingSpecification;
        @Nationalized @Column(name="tieu_chuan_chat_luong", length=1000) String qualityStandard;
        @Column(name="che_do_mua_vu", nullable=false, length=12) String seasonMode = "UNSPECIFIED";
        @Nationalized @Column(name="ghi_chu_mua_vu", length=500) String seasonNote;
        @ElementCollection
        @CollectionTable(name="thang_mua_vu_san_pham", joinColumns=@JoinColumn(name="san_pham_id"))
        @Column(name="thang", nullable=false)
        @org.hibernate.annotations.BatchSize(size=100)
        java.util.Set<Integer> seasonMonths = new java.util.TreeSet<>();
    }
    @Entity(name="Partner") @Table(name="doi_tac")
    @Inheritance(strategy=InheritanceType.SINGLE_TABLE)
    @DiscriminatorColumn(name="loai_doi_tac",length=3)
    @AttributeOverrides({@AttributeOverride(name="id",column=@Column(name="doi_tac_id")),
        @AttributeOverride(name="code",column=@Column(name="ma_doi_tac",nullable=false,length=40)),
        @AttributeOverride(name="name",column=@Column(name="ten_doi_tac",nullable=false,length=200))})
    public abstract static class Partner extends NamedEntry {
        @Nationalized @Column(name="so_dien_thoai",length=30) String phone;
        @Nationalized @Column(name="dia_chi",length=300) String address;
    }
    @Entity(name="Supplier") @DiscriminatorValue("NCC")
    public static class Supplier extends Partner {
        @Column(name="co_anh",nullable=false) boolean hasImage;
        @Column(name="phien_ban_anh",nullable=false) Long imageVersion=0L;
    }
    @Entity(name="Customer") @DiscriminatorValue("KH")
    public static class Customer extends Partner {}

    @Entity(name="StorageLocation") @Table(name="vi_tri_kho")
    @AttributeOverride(name="id", column=@Column(name="vi_tri_id"))
    public static class StorageLocation extends CatalogEntry {
        @Column(name="kho_id", nullable=false) Long warehouseId;
        @Nationalized @Column(name="ma_vi_tri", nullable=false, length=40) String code;
        @Nationalized @Column(name="ten_khu", nullable=false, length=100) String areaName;
        @Nationalized @Column(name="ten_ke", nullable=false, length=100) String rackName;
        @Nationalized @Column(name="ten_tang", nullable=false, length=100) String tierName;
        @Override String code() { return code; }
        @Override String name() { return areaName + " / " + rackName + " / " + tierName; }
    }
}
