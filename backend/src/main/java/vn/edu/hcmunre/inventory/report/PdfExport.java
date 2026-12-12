package vn.edu.hcmunre.inventory.report;

import java.io.*;
import java.text.Normalizer;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;

/** Server-generated documents only; no PDF upload or remote resource loading. */
public final class PdfExport {
    public byte[] write(ExportTable table) {
        try(var document=new PDDocument();var regular=resource("NotoSans-Regular.ttf");var bold=resource("NotoSans-Bold.ttf");var output=new ByteArrayOutputStream()) {
            document.getDocumentInformation().setTitle(table.title());document.getDocumentInformation().setAuthor("Nông Sản");
            var layout=new Layout(document,PDType0Font.load(document,regular),PDType0Font.load(document,bold),table);layout.render();document.save(output);return output.toByteArray();
        }catch(IOException ex){throw new IllegalStateException("Cannot create PDF",ex);}
    }
    private static InputStream resource(String name)throws IOException{var stream=PdfExport.class.getResourceAsStream("/fonts/"+name);if(stream==null)throw new IOException("Bundled font missing");return stream;}
    private static final class Layout {
        private static final float MARGIN=36,BOTTOM=38,LEADING=12,FONT=9;
        private final PDDocument document;private final PDType0Font regular,bold;private final ExportTable table;
        private final PDRectangle size=new PDRectangle(PDRectangle.A4.getHeight(),PDRectangle.A4.getWidth());
        private final Map<Integer,String> glyphs=new HashMap<>();private final float[] widths;
        private PDPageContentStream stream;private float y;private int pages;
        Layout(PDDocument document,PDType0Font regular,PDType0Font bold,ExportTable table){this.document=document;this.regular=regular;this.bold=bold;this.table=table;float total=table.columns().stream().mapToInt(ExportTable.Column::width).sum();widths=new float[table.columns().size()];for(int i=0;i<widths.length;i++)widths[i]=(size.getWidth()-2*MARGIN)*table.columns().get(i).width()/total;}
        void render()throws IOException{
            newPage(false);
            for(var entry:table.metadata().entrySet())paragraph(entry.getKey()+": "+entry.getValue());
            y-=8;header();
            for(var row:table.rows()) {
                var lines=new ArrayList<List<String>>();int count=1;
                for(int i=0;i<row.size();i++){var wrapped=wrap(row.get(i),regular,FONT,widths[i]-12);lines.add(wrapped);count=Math.max(count,wrapped.size());}
                int offset=0;
                while(offset<count){int remaining=count-offset;float height=remaining*LEADING+12;
                    if(y-height<BOTTOM&&offset==0)newPage(true);
                    int take=Math.min(remaining,Math.max(0,(int)((y-BOTTOM-12)/LEADING)));
                    if(take==0){newPage(true);continue;}
                    drawRow(lines,offset,take,false);offset+=take;if(offset<count)newPage(true);
                }
            }
            if(!table.totals().isEmpty()||!table.signatureRoles().isEmpty()) {
                float required=table.totals().size()*20+(!table.signatureRoles().isEmpty()?108:0);
                if(y-required<BOTTOM)newPage(false);y-=14;
                for(var entry:table.totals().entrySet())paragraph(entry.getKey()+": "+entry.getValue());
                if(!table.signatureRoles().isEmpty()) {
                    y-=18;float column=(size.getWidth()-2*MARGIN)/table.signatureRoles().size();
                    for(int i=0;i<table.signatureRoles().size();i++) {
                        String role=table.signatureRoles().get(i);float middle=MARGIN+column*(i+0.5f);
                        text(role,bold,10,middle-bold.getStringWidth(role)*10/2000,y,0.09f,0.30f,0.24f);
                        String hint="(Ký, ghi rõ họ tên)";text(hint,regular,8,middle-regular.getStringWidth(hint)*8/2000,y-16,0.35f,0.42f,0.39f);
                    }y-=78;
                }
            }
            finishPage();
        }
        private void newPage(boolean repeatHeader)throws IOException{
            if(stream!=null)finishPage();var page=new PDPage(size);document.addPage(page);pages++;stream=new PDPageContentStream(document,page);y=size.getHeight()-MARGIN;
            // Native vector leaf mark; no remote image/font request in PDF generation.
            stream.setNonStrokingColor(0.02f,0.45f,0.32f);stream.addRect(MARGIN,y-5,21,21);stream.fill();
            stream.setStrokingColor(1f,1f,1f);stream.setLineWidth(1.2f);stream.moveTo(MARGIN+5,y);stream.curveTo(MARGIN+4,y+9,MARGIN+13,y+13,MARGIN+17,y+13);stream.curveTo(MARGIN+17,y+4,MARGIN+12,y-1,MARGIN+5,y);stream.stroke();stream.moveTo(MARGIN+5,y);stream.lineTo(MARGIN+14,y+10);stream.stroke();
            text("NÔNG SẢN · QUẢN LÝ KHO",bold,10,MARGIN+29,y,0.09f,0.30f,0.24f);y-=26;
            for(String line:wrap(table.title(),bold,18,size.getWidth()-2*MARGIN)){text(line,bold,18,MARGIN,y,0.09f,0.30f,0.24f);y-=23;}
            y-=8;if(repeatHeader)header();
        }
        private void finishPage()throws IOException{
            text("Chứng từ nội bộ · Trang "+pages,regular,8,MARGIN,20,0.35f,0.42f,0.39f);stream.close();stream=null;
        }
        private void paragraph(String value)throws IOException{
            for(String line:wrap(value,regular,10,size.getWidth()-2*MARGIN)){if(y-14<BOTTOM)newPage(false);text(line,regular,10,MARGIN,y,0.12f,0.18f,0.15f);y-=14;}y-=3;
        }
        private void header()throws IOException{
            var lines=new ArrayList<List<String>>();int count=1;
            for(int i=0;i<widths.length;i++){var wrapped=wrap(table.columns().get(i).title(),bold,FONT,widths[i]-12);lines.add(wrapped);count=Math.max(count,wrapped.size());}
            if(y-count*LEADING-12<BOTTOM)newPage(false);drawRow(lines,0,count,true);
        }
        private void drawRow(List<List<String>> lines,int offset,int count,boolean header)throws IOException{
            float height=count*LEADING+12,x=MARGIN;
            if(header){stream.setNonStrokingColor(0.09f,0.30f,0.24f);stream.addRect(MARGIN,y-height,size.getWidth()-2*MARGIN,height);stream.fill();}
            stream.setStrokingColor(0.80f,0.86f,0.82f);stream.setLineWidth(0.4f);
            for(int col=0;col<widths.length;col++){
                stream.addRect(x,y-height,widths[col],height);stream.stroke();var font=header?bold:regular;
                for(int index=0;index<count;index++)if(offset+index<lines.get(col).size()){
                    String value=lines.get(col).get(offset+index);float left=x+6;
                    if(!header&&table.columns().get(col).format()!=ExportTable.Format.TEXT)left=x+widths[col]-6-font.getStringWidth(value)*FONT/1000;
                    text(value,font,FONT,left,y-15-index*LEADING,header?1:0.12f,header?1:0.18f,header?1:0.15f);
                }x+=widths[col];
            }y-=height;
        }
        private void text(String value,PDFont font,float fontSize,float x,float baseline,float r,float g,float b)throws IOException{stream.beginText();stream.setFont(font,fontSize);stream.setNonStrokingColor(r,g,b);stream.newLineAtOffset(x,baseline);stream.showText(value);stream.endText();}
        private List<String> wrap(String value,PDFont font,float fontSize,float width)throws IOException{
            var result=new ArrayList<String>();
            for(String paragraph:clean(value).split("\n",-1)){
                var line=new StringBuilder();
                for(String word:paragraph.split("\\s+")){
                    if(word.isEmpty())continue;String candidate=line.isEmpty()?word:line+" "+word;
                    if(font.getStringWidth(candidate)*fontSize/1000<=width){if(!line.isEmpty())line.append(' ');line.append(word);continue;}
                    if(!line.isEmpty()){result.add(line.toString());line.setLength(0);}
                    for(int code:word.codePoints().toArray()){
                        String character=new String(Character.toChars(code));
                        if(!line.isEmpty()&&font.getStringWidth(line+character)*fontSize/1000>width){result.add(line.toString());line.setLength(0);}line.append(character);
                    }
                }result.add(line.toString());
            }return result;
        }
        private String clean(String value){
            var result=new StringBuilder();Normalizer.normalize(value==null?"":value,Normalizer.Form.NFC).codePoints().forEach(code->{
                if(code==10){result.append('\n');return;}if(Character.isISOControl(code)){result.append(' ');return;}
                result.append(glyphs.computeIfAbsent(code,key->{String character=new String(Character.toChars(key));try{regular.getStringWidth(character);return character;}catch(IOException|IllegalArgumentException ex){return "?";}}));
            });return result.toString();
        }
    }
}
