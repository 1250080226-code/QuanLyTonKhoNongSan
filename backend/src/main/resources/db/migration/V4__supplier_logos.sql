-- Existing supplier records keep their data and start without a logo.
ALTER TABLE dbo.suppliers ADD
    has_image BIT NOT NULL CONSTRAINT DF_supplier_has_image DEFAULT 0,
    image_version BIGINT NOT NULL CONSTRAINT DF_supplier_image_version DEFAULT 0,
    CONSTRAINT CK_supplier_image_version CHECK (image_version >= 0);

CREATE TABLE dbo.supplier_images (
    supplier_id BIGINT NOT NULL CONSTRAINT PK_supplier_images PRIMARY KEY,
    image_data VARBINARY(MAX) NOT NULL,
    CONSTRAINT FK_supplier_image_supplier FOREIGN KEY (supplier_id) REFERENCES dbo.suppliers(supplier_id),
    CONSTRAINT CK_supplier_image_size CHECK (DATALENGTH(image_data) BETWEEN 1 AND 2097152)
);
