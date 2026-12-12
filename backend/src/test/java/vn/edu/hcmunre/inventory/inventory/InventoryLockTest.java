package vn.edu.hcmunre.inventory.inventory;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hcmunre.inventory.common.ApiException;

class InventoryLockTest {
    @Test void everyNegativeApplicationLockResultIncludingDeadlockIsRejected() {
        boolean previous=TransactionSynchronizationManager.isActualTransactionActive();
        try {
            TransactionSynchronizationManager.setActualTransactionActive(true);
            for(int result:new int[]{-1,-2,-3,-999}){
                var jdbc=mock(JdbcTemplate.class);when(jdbc.queryForObject(anyString(),eq(Integer.class),any(Object[].class))).thenReturn(result);
                assertThatThrownBy(()->new InventoryLock(jdbc).stockGate()).isInstanceOfSatisfying(ApiException.class,error->{assertThat(error.code()).isEqualTo("INVENTORY_BUSY");assertThat(error.status().value()).isEqualTo(503);});
            }
        }finally {TransactionSynchronizationManager.setActualTransactionActive(previous);}
    }
}
