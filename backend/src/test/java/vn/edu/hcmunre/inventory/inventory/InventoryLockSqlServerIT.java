package vn.edu.hcmunre.inventory.inventory;

import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.concurrent.*;
import java.util.*;

@SpringBootTest
class InventoryLockSqlServerIT {
    @Autowired InventoryLock locks;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        String url=System.getenv("INVENTORY_TEST_JDBC_URL");
        if (url==null || !url.matches(".*databaseName=NongSanInventory_Test_[a-f0-9]{32};.*")) throw new IllegalStateException("Isolated database required.");
        registry.add("spring.datasource.url",()->url);registry.add("app.bootstrap.enabled",()->false);
    }
    @Test void acquiresApplicationLockAsFirstStatementOfRealTransaction() {
        new TransactionTemplate(transactions).executeWithoutResult(status->{
            locks.stockGate();
            assertThat(jdbc.queryForObject("SELECT @@TRANCOUNT",Integer.class)).isPositive();
            assertThat(jdbc.update("INSERT INTO kho(ma_kho,ten_kho) VALUES (?,N'Kho kiểm tra khóa')","lock-"+UUID.randomUUID().toString().substring(0,8))).isEqualTo(1);
            status.setRollbackOnly();
        });
        new TransactionTemplate(transactions).executeWithoutResult(status->locks.catalogWrite());
    }
    @Test void forcedSqlDeadlockRollsBackVictimAndIsTranslatedToRetryableFailure() throws Exception {
        String table="test_deadlock_"+UUID.randomUUID().toString().replace("-","");
        jdbc.execute("CREATE TABLE "+table+"(id int NOT NULL PRIMARY KEY,counter int NOT NULL)");jdbc.update("INSERT INTO "+table+" VALUES(1,0),(2,0)");
        var ready=new CountDownLatch(2);var start=new CountDownLatch(1);var executor=Executors.newFixedThreadPool(2);
        try {
            var tasks=new ArrayList<Future<String>>();
            for(int id:List.of(1,2))tasks.add(executor.submit(()->{
                try {new TransactionTemplate(transactions).executeWithoutResult(status->{
                    jdbc.update("UPDATE "+table+" WITH(ROWLOCK) SET counter=counter+1 WHERE id=?",id);ready.countDown();
                    try{if(!start.await(10,TimeUnit.SECONDS))throw new IllegalStateException("barrier timeout");}catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}
                    jdbc.update("UPDATE "+table+" WITH(ROWLOCK) SET counter=counter+1 WHERE id=?",3-id);
                });return "COMMITTED";}catch(org.springframework.dao.PessimisticLockingFailureException ex){return "RETRYABLE";}
            }));
            assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();
            assertThat(List.of(tasks.get(0).get(25,TimeUnit.SECONDS),tasks.get(1).get(25,TimeUnit.SECONDS))).containsExactlyInAnyOrder("COMMITTED","RETRYABLE");
            assertThat(jdbc.queryForObject("SELECT SUM(counter) FROM "+table,Integer.class)).isEqualTo(2);
        }finally {start.countDown();executor.shutdownNow();executor.awaitTermination(5,TimeUnit.SECONDS);jdbc.execute("DROP TABLE "+table);}
    }
}
