CREATE TABLE dbo.issue_sales_revisions (
    sale_id BIGINT IDENTITY NOT NULL PRIMARY KEY,
    issue_id BIGINT NOT NULL REFERENCES dbo.issues(issue_id),
    revision_number BIGINT NOT NULL CHECK(revision_number>0),
    sale_kind VARCHAR(8) NOT NULL CHECK(sale_kind IN ('SALE','NON_SALE')),
    reason NVARCHAR(500) NOT NULL,
    created_by BIGINT NOT NULL REFERENCES dbo.app_users(user_id),
    created_at DATETIME2(3) NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT UQ_issue_sale_revision UNIQUE(issue_id,revision_number)
);
CREATE TABLE dbo.issue_sale_prices (
    sale_id BIGINT NOT NULL REFERENCES dbo.issue_sales_revisions(sale_id),
    issue_line_id BIGINT NOT NULL REFERENCES dbo.issue_lines(issue_line_id),
    unit_price DECIMAL(18,2) NOT NULL CHECK(unit_price>=0),
    CONSTRAINT PK_issue_sale_prices PRIMARY KEY(sale_id,issue_line_id)
);
GO
CREATE VIEW dbo.v_issue_revenue AS
SELECT i.issue_id,i.issue_code,i.warehouse_id,i.customer_id,c.customer_name,i.posted_at,
       s.sale_id,s.revision_number,s.sale_kind,
       CASE WHEN s.sale_kind='SALE' THEN totals.revenue WHEN s.sale_kind='NON_SALE' THEN CONVERT(DECIMAL(38,2),0) END AS revenue
FROM dbo.issues i JOIN dbo.customers c ON c.customer_id=i.customer_id
OUTER APPLY(SELECT TOP(1) sale_id,revision_number,sale_kind FROM dbo.issue_sales_revisions s WHERE s.issue_id=i.issue_id ORDER BY revision_number DESC) s
OUTER APPLY(SELECT CONVERT(DECIMAL(38,2),SUM(ROUND(CONVERT(DECIMAL(19,3),l.requested_quantity)*p.unit_price,2))) AS revenue FROM dbo.issue_sale_prices p JOIN dbo.issue_lines l ON l.issue_line_id=p.issue_line_id WHERE p.sale_id=s.sale_id) totals
WHERE i.status='POSTED';
