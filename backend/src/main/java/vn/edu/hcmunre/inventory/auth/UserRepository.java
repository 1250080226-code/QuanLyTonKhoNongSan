package vn.edu.hcmunre.inventory.auth;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<AppUser, Long> {
    @EntityGraph(attributePaths = {"roles", "warehouseIds"})
    Optional<AppUser> findByUsername(String username);

    @EntityGraph(attributePaths = {"roles", "warehouseIds"})
    @Query("select u from AppUser u where u.id = :id")
    Optional<AppUser> findWithAccessById(@Param("id") long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where u.id = :id")
    Optional<AppUser> lockById(@Param("id") long id);

    @Query("select count(distinct u.id) from AppUser u join u.roles r where u.active = true and r = :role")
    long countActiveWithRole(@Param("role") RoleCode role);

    boolean existsByUsername(String username);
}
