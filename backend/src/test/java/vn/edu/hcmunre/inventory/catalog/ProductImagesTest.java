package vn.edu.hcmunre.inventory.catalog;

import static org.assertj.core.api.Assertions.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import vn.edu.hcmunre.inventory.common.ApiException;

class ProductImagesTest {
    @Test
    void acceptsPngAndJpegAndBoundsTheStoredThumbnail() throws Exception {
        for (String type : new String[]{"png", "jpeg"}) {
            byte[] result = ProductImages.normalize(image(640, 480, type));
            var decoded = ImageIO.read(new ByteArrayInputStream(result));
            assertThat(decoded.getWidth()).isEqualTo(320);
            assertThat(decoded.getHeight()).isEqualTo(240);
            assertThat(result[0]).isEqualTo((byte)0x89); // PNG signature, also for JPEG input.
        }
    }
    @Test
    void rejectsUnsupportedOrMismatchedTypesAndInvalidBytes() throws Exception {
        for (String input : new String[]{"data:image/svg+xml;base64,PHN2Zy8+", "data:image/png;base64,invalid!",
                "data:image/png;base64,dGV4dA==", image(2, 2, "png").replace("image/png", "image/jpeg")}) {
            assertThatThrownBy(() -> ProductImages.normalize(input)).isInstanceOf(ApiException.class);
        }
    }
    @Test
    void rejectsOversizedFilesAndDimensions() throws Exception {
        String tooLarge = "data:image/png;base64," + Base64.getEncoder().encodeToString(new byte[ProductImages.MAX_BYTES + 1]);
        assertThatThrownBy(() -> ProductImages.normalize(tooLarge)).isInstanceOf(ApiException.class);
        String tooWide = image(4097, 1, "png");
        assertThatThrownBy(() -> ProductImages.normalize(tooWide)).isInstanceOf(ApiException.class);
    }
    private String image(int width, int height, String type) throws IOException {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), type, output);
        return "data:image/" + type + ";base64," + Base64.getEncoder().encodeToString(output.toByteArray());
    }
}
