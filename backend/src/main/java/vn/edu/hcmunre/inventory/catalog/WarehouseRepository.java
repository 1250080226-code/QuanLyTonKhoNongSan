package vn.edu.hcmunre.inventory.catalog;

import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface WarehouseRepository extends JpaRepository<Warehouse,Long> {
    Page<Warehouse> findByActiveTrue(Pageable pageable);
    Page<Warehouse> findByIdInAndActiveTrue(Collection<Long> ids, Pageable pageable);
    Optional<Warehouse> findByIdAndActiveTrue(long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Warehouse w where w.id=:id")
    Optional<Warehouse> lockById(@Param("id") long id);
    @Query(value="SELECT COUNT_BIG(*) FROM ton_kho b JOIN vi_tri_kho l ON l.vi_tri_id=b.vi_tri_id WHERE l.kho_id=:id AND b.so_luong_ton>0", nativeQuery=true)
    long stockRows(@Param("id") long id);
}
