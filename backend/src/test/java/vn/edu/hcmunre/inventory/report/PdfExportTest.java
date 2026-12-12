package vn.edu.hcmunre.inventory.report;

import java.nio.file.*;
import java.util.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class PdfExportTest {
    @Test void unicodeDocumentEmbedsFontsAndKeepsAllRowsAcrossPages() throws Exception {
        var rows=new ArrayList<List<String>>();for(int i=1;i<=100;i++)rows.add(List.of("Gạo ST25 – Nông sản LAST_"+i,"10.125"));
        var table=new ExportTable("Phiếu kiểm kê nông sản",List.of(ExportTable.text("Nông sản",50),ExportTable.quantity("Số lượng")),rows,Map.of("Người lập","Nguyễn Ngọc Cát Tường","Ghi chú","Kiểm đếm đầy đủ; tên không hỗ trợ font: 🌾"),List.of(),Map.of("Tổng chênh lệch (VND)","12500.25"),List.of("Người lập phiếu","Thủ kho","Người duyệt"));
        byte[] bytes=new PdfExport().write(table);
        try(var document=Loader.loadPDF(bytes)){
            assertThat(document.getNumberOfPages()).isGreaterThan(1);String text=new PDFTextStripper().getText(document);
            assertThat(text).contains("Phiếu kiểm kê nông sản","Nguyễn Ngọc Cát Tường","Gạo ST25","LAST_100","10.125");
            assertThat(text).contains("Tổng chênh lệch (VND)","12500.25","Người lập phiếu","Thủ kho","Người duyệt","Ký, ghi rõ họ tên");
            for(int page=1;page<=document.getNumberOfPages();page++){
                var stripper=new PDFTextStripper();stripper.setStartPage(page);stripper.setEndPage(page);
                assertThat(stripper.getText(document)).as("Header page %s",page).contains("NÔNG SẢN","Phiếu kiểm kê nông sản","Nông sản","Số lượng");
            }
            for(var page:document.getPages())for(var name:page.getResources().getFontNames())assertThat(page.getResources().getFont(name).isEmbedded()).isTrue();
        }
        Path output=Path.of("target/export-verification/unicode-multipage.pdf");Files.createDirectories(output.getParent());Files.write(output,bytes);
    }
}
