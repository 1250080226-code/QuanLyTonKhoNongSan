-- Additive migration: existing products keep their data and have no image.
ALTER TABLE dbo.products ADD
    has_image BIT NOT NULL CONSTRAINT DF_product_has_image DEFAULT 0,
    image_version BIGINT NOT NULL CONSTRAINT DF_product_image_version DEFAULT 0,
    CONSTRAINT CK_product_image_version CHECK (image_version >= 0);

CREATE TABLE dbo.product_images (
    product_id BIGINT NOT NULL CONSTRAINT PK_product_images PRIMARY KEY,
    image_data VARBINARY(MAX) NOT NULL,
    CONSTRAINT FK_product_image_product FOREIGN KEY (product_id) REFERENCES dbo.products(product_id),
    CONSTRAINT CK_product_image_size CHECK (DATALENGTH(image_data) BETWEEN 1 AND 2097152)
);
