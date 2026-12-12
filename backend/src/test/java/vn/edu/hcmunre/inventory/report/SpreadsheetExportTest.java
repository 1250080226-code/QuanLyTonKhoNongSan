package vn.edu.hcmunre.inventory.report;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class SpreadsheetExportTest {
    @Test void expiryFillsPreserveNumericFormatsAndTotals() throws Exception {
        var table=new ExportTable("Cận hạn",List.of(ExportTable.text("Lô",30),ExportTable.quantity("Tồn"),ExportTable.money("Giá trị")),List.of(List.of("LO-1","0.125","12.34")),Map.of(),List.of(ExportTable.Tone.CRITICAL),Map.of("Tổng tiền","12.34"),List.of());
        var entries=new HashMap<String,String>();try(var zip=new ZipInputStream(new ByteArrayInputStream(new SpreadsheetExport().write(table)))){for(var entry=zip.getNextEntry();entry!=null;entry=zip.getNextEntry())entries.put(entry.getName(),new String(zip.readAllBytes(),StandardCharsets.UTF_8));}
        assertThat(entries.get("xl/worksheets/sheet1.xml")).contains("r=\"A2\" s=\"8\" t=\"inlineStr\"","r=\"B2\" s=\"9\" t=\"n\"","r=\"C2\" s=\"10\" t=\"n\"");
        assertThat(entries.get("xl/styles.xml")).contains("FFFFEDD5","numFmtId=\"164\" fontId=\"0\" fillId=\"4\"","numFmtId=\"165\" fontId=\"0\" fillId=\"4\"");
        assertThat(entries.get("xl/worksheets/sheet2.xml")).contains("Tổng tiền","12.34");
    }
    @Test void workbookKeepsUnicodeAndUntrustedTextLiteralWithoutRoundingLargeNumbers() throws Exception {
        var table=new ExportTable("Tồn kho nông sản",List.of(ExportTable.text("Nông sản",30),ExportTable.quantity("Số lượng")),List.of(List.of("=HYPERLINK(\"https://example.invalid\") & <Gạo>","0.125"),List.of("Gạo ST25 tiếng Việt","9999999999999999.999")),Map.of("Kho","Kho thử"));
        byte[] file=new SpreadsheetExport().write(table);var entries=new HashMap<String,byte[]>();
        try(var zip=new ZipInputStream(new ByteArrayInputStream(file))){ZipEntry entry;while((entry=zip.getNextEntry())!=null)entries.put(entry.getName(),zip.readAllBytes());}
        assertThat(entries).containsKeys("[Content_Types].xml","xl/workbook.xml","xl/worksheets/sheet1.xml","xl/worksheets/sheet2.xml","xl/styles.xml");
        var factory=DocumentBuilderFactory.newInstance();factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);factory.setNamespaceAware(true);
        var xml=factory.newDocumentBuilder().parse(new ByteArrayInputStream(entries.get("xl/worksheets/sheet1.xml")));
        assertThat(xml.getElementsByTagNameNS("*","f").getLength()).isZero();
        assertThat(xml.getDocumentElement().getTextContent()).contains("=HYPERLINK", "& <Gạo>","Gạo ST25 tiếng Việt","9999999999999999.999");
        String sheet=new String(entries.get("xl/worksheets/sheet1.xml"),StandardCharsets.UTF_8);
        assertThat(sheet).contains("r=\"B2\" s=\"2\" t=\"n\"").contains("r=\"B3\" s=\"4\" t=\"inlineStr\"");
    }
}
