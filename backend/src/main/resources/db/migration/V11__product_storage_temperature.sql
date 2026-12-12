ALTER TABLE dbo.products ADD storage_temperature_min DECIMAL(4,1) NULL,storage_temperature_max DECIMAL(4,1) NULL;
GO
ALTER TABLE dbo.products ADD CONSTRAINT CK_product_storage_temperature CHECK(
    (storage_temperature_min IS NULL AND storage_temperature_max IS NULL)
    OR (storage_temperature_min IS NOT NULL AND storage_temperature_max IS NOT NULL
        AND storage_temperature_min>=-80 AND storage_temperature_max<=80 AND storage_temperature_min<=storage_temperature_max)
);
