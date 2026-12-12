package vn.edu.hcmunre.inventory.catalog;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Base64;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.ApiException;

@Repository
public class ProductImages {
    static final int MAX_BYTES = 2 * 1024 * 1024;
    private final JdbcTemplate jdbc;
    public ProductImages(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    byte[] read(long productId) {
        var rows = jdbc.query("SELECT du_lieu_anh FROM san_pham WHERE san_pham_id=? AND co_anh=1 AND du_lieu_anh IS NOT NULL", (row, index) -> row.getBytes(1), productId);
        if (rows.isEmpty()) throw ApiException.notFound();
        return rows.getFirst();
    }

    // The caller holds the product lock and shares this datasource transaction.
    void save(long productId, byte[] image) {
        int updated = jdbc.update("UPDATE san_pham SET du_lieu_anh=? WHERE san_pham_id=?", statement -> {
            statement.setBytes(1, image.length == 0 ? null : image);
            statement.setLong(2, productId);
        });
        if (updated != 1) throw ApiException.notFound();
    }

    static byte[] normalize(String dataUrl) {
        if (dataUrl.length() > 2800000) throw invalid();
        String format;
        String prefix;
        if (dataUrl.startsWith("data:image/png;base64,")) { format = "png"; prefix = "data:image/png;base64,"; }
        else if (dataUrl.startsWith("data:image/jpeg;base64,")) { format = "jpeg"; prefix = "data:image/jpeg;base64,"; }
        else throw invalid();
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(dataUrl.substring(prefix.length())); }
        catch (IllegalArgumentException ex) { throw invalid(); }
        if (bytes.length == 0 || bytes.length > MAX_BYTES) throw invalid();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalid();
            var reader = readers.next();
            try {
                if (!reader.getFormatName().equalsIgnoreCase(format)) throw invalid();
                reader.setInput(input, true, true);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                // Reject excessive dimensions before allocating decoded pixels.
                if (width < 1 || height < 1 || width > 4096 || height > 4096 || (long)width * height > 12000000) throw invalid();
                BufferedImage source = reader.read(0);
                double scale = Math.min(1.0, 320.0 / Math.max(width, height));
                var thumbnail = new BufferedImage(Math.max(1, (int)(width * scale)), Math.max(1, (int)(height * scale)), BufferedImage.TYPE_INT_ARGB);
                var graphics = thumbnail.createGraphics();
                try {
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    graphics.drawImage(source, 0, 0, thumbnail.getWidth(), thumbnail.getHeight(), null);
                } finally { graphics.dispose(); }
                var output = new ByteArrayOutputStream();
                // Re-encode pixels only: uploaded metadata and original files are not served.
                if (!ImageIO.write(thumbnail, "png", output)) throw invalid();
                return output.toByteArray();
            } finally { reader.dispose(); }
        } catch (IOException | IllegalArgumentException ex) { throw invalid(); }
    }

    private static ApiException invalid() {
        return ApiException.invalid("Chọn ảnh PNG hoặc JPEG hợp lệ, tối đa 2 MB và 4096 px mỗi chiều (tối đa 12 triệu điểm ảnh).");
    }
}
