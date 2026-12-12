package vn.edu.hcmunre.inventory.report;

import java.util.*;
import vn.edu.hcmunre.inventory.common.ApiException;

public record ExportTable(String title,List<Column> columns,List<List<String>> rows,Map<String,String> metadata,List<Tone> rowTones,Map<String,String> totals,List<String> signatureRoles) {
    public enum Format {TEXT,QUANTITY,MONEY}
    public enum Tone {NORMAL,CAUTION,CRITICAL,EXPIRED}
    public ExportTable(String title,List<Column> columns,List<List<String>> rows,Map<String,String> metadata) {this(title,columns,rows,metadata,List.of(),Map.of(),List.of());}
    public record Column(String title,int width,Format format) {}
    public ExportTable {
        if(rows.size()>5000)throw ApiException.invalid("File giới hạn 5.000 dòng. Hãy thu hẹp bộ lọc.");
        columns=List.copyOf(columns);rows=rows.stream().map(row->row.stream().map(value->value==null?"":value).toList()).toList();metadata=Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
        int count=columns.size();if(count==0||count>20||rows.stream().anyMatch(row->row.size()!=count))throw new IllegalArgumentException("Invalid export table");
        rowTones=List.copyOf(rowTones);totals=Collections.unmodifiableMap(new LinkedHashMap<>(totals));signatureRoles=List.copyOf(signatureRoles);
        if((!rowTones.isEmpty()&&rowTones.size()!=rows.size())||signatureRoles.size()>4)throw new IllegalArgumentException("Invalid export annotations");
    }
    public static Column text(String title,int width){return new Column(title,width,Format.TEXT);}
    public static Column quantity(String title){return new Column(title,14,Format.QUANTITY);}
    public static Column money(String title){return new Column(title,20,Format.MONEY);}
}
