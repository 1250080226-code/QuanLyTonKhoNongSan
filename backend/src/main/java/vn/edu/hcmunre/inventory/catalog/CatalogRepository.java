package vn.edu.hcmunre.inventory.catalog;

import jakarta.persistence.*;
import java.util.*;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.PageResponse;
import static vn.edu.hcmunre.inventory.catalog.CatalogModels.*;

@Repository
public class CatalogRepository {
    public enum Kind {
        CATEGORIES(Category.class), UNITS(Unit.class), PRODUCTS(Product.class),
        SUPPLIERS(Supplier.class), CUSTOMERS(Customer.class), LOCATIONS(StorageLocation.class);
        final Class<? extends CatalogEntry> type;
        Kind(Class<? extends CatalogEntry> type) { this.type = type; }
        String entity() { return type.getAnnotation(Entity.class).name(); }
    }
    @PersistenceContext EntityManager em;

    PageResponse<CatalogEntry> list(Kind kind, Long warehouseId, String search, Boolean active, int page, int size) {
        // Entity/property names come only from the enum, never from request text.
        String where = " where 1=1";
        if (kind == Kind.LOCATIONS) where += " and e.warehouseId=:warehouse";
        if (active != null) where += " and e.active=:active";
        if (!search.isEmpty()) where += " and (lower(e.code) like :search escape '!' or lower(" +
                (kind == Kind.LOCATIONS ? "concat(e.areaName,' ',e.rackName,' ',e.tierName)" : "e.name") + ") like :search escape '!')";
        var query = em.createQuery("select e from " + kind.entity() + " e" + where + " order by e.code,e.id", CatalogEntry.class);
        var count = em.createQuery("select count(e) from " + kind.entity() + " e" + where, Long.class);
        for (var q : List.of(query, count)) {
            if (kind == Kind.LOCATIONS) q.setParameter("warehouse", warehouseId);
            if (active != null) q.setParameter("active", active);
            if (!search.isEmpty()) q.setParameter("search", "%" + search.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_").replace("[", "![") + "%");
        }
        long total = count.getSingleResult();
        return new PageResponse<>(query.setFirstResult(Math.multiplyExact(page, size)).setMaxResults(size).getResultList(),
                page, size, total, (int) ((total + size - 1) / size));
    }
    CatalogEntry find(Kind kind, long id, boolean lock) {
        var query=em.createQuery("select e from "+kind.entity()+" e where e.id=:id",CatalogEntry.class).setParameter("id",id);
        if(lock)query.setLockMode(LockModeType.PESSIMISTIC_WRITE);
        var rows=query.getResultList();return rows.isEmpty()?null:rows.getFirst();
    }
    void insert(CatalogEntry entry) { em.persist(entry); }
    void flush() { em.flush(); }
    boolean referencedUnit(long id) {
        return em.createQuery("select count(p) from Product p where p.unitId=:id", Long.class).setParameter("id", id).getSingleResult() > 0;
    }
    boolean hasLots(long productId) {
        return ((Number)em.createNativeQuery("SELECT COUNT_BIG(*) FROM lo_hang WHERE san_pham_id=?").setParameter(1, productId).getSingleResult()).longValue() > 0;
    }
    boolean locationHasStock(long id) {
        return ((Number)em.createNativeQuery("SELECT COUNT_BIG(*) FROM ton_kho WHERE vi_tri_id=? AND so_luong_ton>0").setParameter(1, id).getSingleResult()).longValue() > 0;
    }
}
