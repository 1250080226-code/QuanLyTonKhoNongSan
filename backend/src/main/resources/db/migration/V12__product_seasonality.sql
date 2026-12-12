ALTER TABLE dbo.products ADD
    season_mode VARCHAR(12) NOT NULL CONSTRAINT DF_product_season_mode DEFAULT 'UNSPECIFIED',
    season_note NVARCHAR(500) NULL;
GO
ALTER TABLE dbo.products ADD CONSTRAINT CK_product_season_mode
    CHECK (season_mode IN ('UNSPECIFIED','YEAR_ROUND','MONTHLY'));
GO
CREATE TABLE dbo.product_season_months (
    product_id BIGINT NOT NULL,
    month_number INT NOT NULL,
    CONSTRAINT PK_product_season_months PRIMARY KEY (product_id,month_number),
    CONSTRAINT FK_product_season_month FOREIGN KEY (product_id) REFERENCES dbo.products(product_id),
    CONSTRAINT CK_product_season_month CHECK (month_number BETWEEN 1 AND 12)
);
