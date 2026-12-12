package vn.edu.hcmunre.inventory.inventory;

import java.util.Collection;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hcmunre.inventory.common.ApiException;

@Component
public class InventoryLock {
    private final JdbcTemplate jdbc;
    public InventoryLock(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public void stockGate() { acquire("inventory:catalog", "Shared"); }
    public void catalogWrite() { acquire("inventory:catalog", "Exclusive"); }
    public void creation(long user,DocumentRepository.Kind kind,String keyHash) { acquire("inventory:create:"+user+":"+kind.name()+":"+keyHash,"Exclusive"); }
    public void warehouse(long warehouse,boolean snapshot) { acquire("inventory:snapshot:"+warehouse,snapshot?"Exclusive":"Shared"); }
    public void products(long warehouse, Collection<Long> products) {
        products.stream().distinct().sorted().forEach(product -> acquire("inventory:" + warehouse + ":" + product, "Exclusive"));
    }
    private void acquire(String resource, String mode) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) throw new IllegalStateException("Inventory locks require a transaction.");
        // SQL Server's implicit transaction starts on table access, not EXEC.
        // Materialize it before requesting a transaction-owned application lock.
        jdbc.queryForObject("SELECT COUNT(*) FROM dbo.kho", Integer.class);
        Integer result = jdbc.queryForObject("DECLARE @r int; EXEC @r=sys.sp_getapplock @Resource=?,@LockMode=?,@LockOwner='Transaction',@LockTimeout=3000,@DbPrincipal='public'; SELECT @r;", Integer.class, resource, mode);
        if (result == null || result < 0) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "INVENTORY_BUSY", "Kho đang được cập nhật. Vui lòng thử lại.");
    }
}
