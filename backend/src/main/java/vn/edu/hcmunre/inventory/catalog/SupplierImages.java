package vn.edu.hcmunre.inventory.catalog;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.ApiException;

@Repository
public class SupplierImages {
    private final JdbcTemplate jdbc;
    public SupplierImages(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    byte[] read(long supplierId) {
        var rows = jdbc.query("SELECT du_lieu_anh FROM doi_tac WHERE doi_tac_id=? AND loai_doi_tac='NCC' AND co_anh=1 AND du_lieu_anh IS NOT NULL", (row, index) -> row.getBytes(1), supplierId);
        if (rows.isEmpty()) throw ApiException.notFound();
        return rows.getFirst();
    }

    // The caller holds the supplier lock and shares this datasource transaction.
    void save(long supplierId, byte[] image) {
        int updated = jdbc.update("UPDATE doi_tac SET du_lieu_anh=? WHERE doi_tac_id=? AND loai_doi_tac='NCC'", statement -> {
            statement.setBytes(1, image.length == 0 ? null : image);
            statement.setLong(2, supplierId);
        });
        if (updated != 1) throw ApiException.notFound();
    }
}
