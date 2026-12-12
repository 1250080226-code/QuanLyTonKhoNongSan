-- Additive, opt-in publication. Existing products remain private.
ALTER TABLE dbo.products ADD
    is_published BIT NOT NULL CONSTRAINT DF_products_is_published DEFAULT 0,
    public_description NVARCHAR(1000) NULL,
    packaging_specification NVARCHAR(500) NULL,
    quality_standard NVARCHAR(1000) NULL;
