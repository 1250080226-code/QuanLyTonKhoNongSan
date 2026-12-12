package vn.edu.hcmunre.inventory.report;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import static vn.edu.hcmunre.inventory.report.ExportTable.*;

/** Minimal OOXML writer: untrusted content is always inline text, never a formula. */
public final class SpreadsheetExport {
    private static final String NS="http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    public byte[] write(ExportTable table) {
        try(var bytes=new ByteArrayOutputStream();var zip=new ZipOutputStream(bytes,StandardCharsets.UTF_8)) {
            entry(zip,"[Content_Types].xml","""
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/><Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/></Types>
                """);
            entry(zip,"_rels/.rels","""
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/></Relationships>
                """);
            entry(zip,"xl/workbook.xml","<workbook xmlns=\""+NS+"\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><bookViews><workbookView/></bookViews><sheets><sheet name=\"Báo cáo\" sheetId=\"1\" r:id=\"rId1\"/><sheet name=\"Thông tin\" sheetId=\"2\" r:id=\"rId2\"/></sheets></workbook>");
            entry(zip,"xl/_rels/workbook.xml.rels","""
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>
                """);
            entry(zip,"docProps/core.xml","<cp:coreProperties xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\"><dc:title>"+xml(table.title())+"</dc:title><dc:creator>Nông Sản</dc:creator></cp:coreProperties>");
            entry(zip,"docProps/app.xml","<Properties xmlns=\"http://schemas.openxmlformats.org/officeDocument/2006/extended-properties\"><Application>NongSanInventory</Application></Properties>");
            entry(zip,"xl/styles.xml",styles());entry(zip,"xl/worksheets/sheet1.xml",sheet(table.columns(),table.rows(),table.rowTones()));
            var notes=new ArrayList<List<String>>();notes.add(List.of("Báo cáo",table.title()));table.metadata().forEach((key,value)->notes.add(List.of(key,value==null?"":value)));
            notes.add(List.of("Độ chính xác","Số lượng tối đa 3 số lẻ; tiền 2 số lẻ. Số vượt 15 chữ số có nghĩa được lưu dưới dạng văn bản để Excel không làm tròn."));
            notes.add(List.of("Dữ liệu văn bản","Mã, tên và lý do được lưu dạng chuỗi, không phải công thức Excel."));
            table.totals().forEach((key,value)->notes.add(List.of(key,value)));
            if(!table.signatureRoles().isEmpty())notes.add(List.of("Xác nhận",String.join(" · ",table.signatureRoles())));
            entry(zip,"xl/worksheets/sheet2.xml",sheet(List.of(text("Thông tin",28),text("Nội dung",80)),notes,List.of()));
            zip.finish();return bytes.toByteArray();
        }catch(IOException ex){throw new IllegalStateException("Cannot create workbook",ex);}
    }
    private String sheet(List<Column> columns,List<List<String>> rows,List<ExportTable.Tone> tones) {
        String last=column(columns.size()-1)+(rows.size()+1);var out=new StringBuilder("<worksheet xmlns=\"").append(NS).append("\"><sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr><dimension ref=\"A1:").append(last).append("\"/><sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><sheetFormatPr defaultRowHeight=\"18\"/><cols>");
        for(int i=0;i<columns.size();i++)out.append("<col min=\"").append(i+1).append("\" max=\"").append(i+1).append("\" width=\"").append(columns.get(i).width()).append("\" customWidth=\"1\"/>");
        out.append("</cols><sheetData><row r=\"1\" ht=\"34\" customHeight=\"1\">");for(int i=0;i<columns.size();i++)cell(out,column(i)+"1",columns.get(i).title(),1,false);out.append("</row>");
        for(int row=0;row<rows.size();row++){
            out.append("<row r=\"").append(row+2).append("\">");
            for(int col=0;col<columns.size();col++){
                String value=rows.get(row).get(col);boolean numeric=columns.get(col).format()!=Format.TEXT&&value.matches("-?[0-9]+(\\.[0-9]+)?")&&new BigDecimal(value).precision()<=15;
                int style=numeric?(columns.get(col).format()==Format.QUANTITY?2:3):4;
                if(!tones.isEmpty()&&tones.get(row)!=ExportTable.Tone.NORMAL)style=5+(tones.get(row).ordinal()-1)*3+(numeric?(columns.get(col).format()==Format.QUANTITY?1:2):0);
                cell(out,column(col)+(row+2),value,style,numeric);
            }out.append("</row>");
        }
        return out.append("</sheetData><autoFilter ref=\"A1:").append(last).append("\"/><pageMargins left=\"0.3\" right=\"0.3\" top=\"0.5\" bottom=\"0.5\" header=\"0.2\" footer=\"0.2\"/><pageSetup orientation=\"landscape\" paperSize=\"9\" fitToWidth=\"1\" fitToHeight=\"0\"/></worksheet>").toString();
    }
    private static void cell(StringBuilder out,String reference,String value,int style,boolean number){out.append("<c r=\"").append(reference).append("\" s=\"").append(style).append("\" t=\"").append(number?"n":"inlineStr").append("\">");if(number)out.append("<v>").append(value).append("</v>");else out.append("<is><t xml:space=\"preserve\">").append(xml(value)).append("</t></is>");out.append("</c>");}
    private static String column(int index){StringBuilder value=new StringBuilder();for(int i=index+1;i>0;i=(i-1)/26)value.append((char)('A'+(i-1)%26));return value.reverse().toString();}
    private static void entry(ZipOutputStream zip,String path,String value)throws IOException{zip.putNextEntry(new ZipEntry(path));zip.write(("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"+value).getBytes(StandardCharsets.UTF_8));zip.closeEntry();}
    static String xml(String value){var clean=new StringBuilder();value.codePoints().filter(cp->cp==9||cp==10||cp==13||(cp>=32&&cp<=0xd7ff)||(cp>=0xe000&&cp<=0xfffd)||(cp>=0x10000&&cp<=0x10ffff)).forEach(clean::appendCodePoint);return clean.toString().replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
    private static String styles(){String base= """
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="2"><numFmt numFmtId="164" formatCode="#,##0.000"/><numFmt numFmtId="165" formatCode="#,##0.00"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF174D3D"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="2"><border/><border><left style="thin"><color rgb="FFD9E4DA"/></left><right style="thin"><color rgb="FFD9E4DA"/></right><top style="thin"><color rgb="FFD9E4DA"/></top><bottom style="thin"><color rgb="FFD9E4DA"/></bottom></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="5"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyAlignment="1"><alignment wrapText="1" vertical="center"/></xf><xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1"/><xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1"/><xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyAlignment="1"><alignment wrapText="1" vertical="top"/></xf></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>
        """;
        var fills=new StringBuilder();for(String color:List.of("FFFFF4D6","FFFFEDD5","FFFEE2E2"))fills.append("<fill><patternFill patternType=\"solid\"><fgColor rgb=\"").append(color).append("\"/><bgColor indexed=\"64\"/></patternFill></fill>");
        var formats=new StringBuilder();for(int fill=3;fill<=5;fill++)for(int format:List.of(0,164,165))formats.append("<xf numFmtId=\"").append(format).append("\" fontId=\"0\" fillId=\"").append(fill).append("\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyFill=\"1\" applyAlignment=\"1\"><alignment wrapText=\"1\" vertical=\"top\"/></xf>");
        return base.replace("<fills count=\"3\">","<fills count=\"6\">").replace("</fills>",fills+"</fills>").replace("<cellXfs count=\"5\">","<cellXfs count=\"14\">").replace("</cellXfs>",formats+"</cellXfs>");
    }
}
