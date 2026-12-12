package vn.edu.hcmunre.inventory.common;

import java.sql.SQLException;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SchemaMigrationConfiguration {
    @Bean
    FlywayMigrationStrategy preserveExistingMigrationHistory() {
        return flyway -> {
            // The configured history table must be found before Flyway validates
            // V1-V12. Preserve its rows/checksums rather than baselining again.
            try (var connection = flyway.getConfiguration().getDataSource().getConnection()) {
                connection.setAutoCommit(true);
                try (var statement = connection.createStatement()) {
                    statement.execute("""
                        SET XACT_ABORT ON;
                        BEGIN TRY
                        BEGIN TRANSACTION;
                        DECLARE @result int;
                        EXEC @result=sys.sp_getapplock @Resource=N'inventory:schema-history-rename',
                            @LockMode=N'Exclusive',@LockOwner=N'Transaction',@LockTimeout=30000;
                        IF @result<0 THROW 51031,'Khong the khoa lich su cap nhat CSDL.',1;
                        IF OBJECT_ID(N'dbo.flyway_schema_history',N'U') IS NOT NULL
                        BEGIN
                            IF OBJECT_ID(N'dbo.lich_su_cap_nhat_csdl') IS NOT NULL
                                THROW 51032,'Hai bang lich su cung ton tai; dung de tranh ghi de.',1;
                            EXEC sys.sp_rename N'dbo.flyway_schema_history',N'lich_su_cap_nhat_csdl',N'OBJECT';
                        END;
                        COMMIT TRANSACTION;
                        END TRY
                        BEGIN CATCH
                            IF @@TRANCOUNT>0 ROLLBACK TRANSACTION;
                            THROW;
                        END CATCH;
                        """);
                }
            } catch (SQLException failure) {
                throw new IllegalStateException("Khong the chuyen ten lich su cap nhat CSDL.", failure);
            }
            flyway.migrate();
        };
    }
}
