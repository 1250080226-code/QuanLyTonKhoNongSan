package vn.edu.hcmunre.inventory.report;

import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.auth.SessionUser;

@RestController @RequestMapping("/api/v1")
public class ExportController {
    private final ExportDataService data;
    public ExportController(ExportDataService data){this.data=data;}
    @GetMapping("/reports/{kind}.xlsx") ResponseEntity<byte[]> spreadsheet(@AuthenticationPrincipal SessionUser user,@PathVariable String kind,@Valid @ModelAttribute ReportFilter filter){return file(new SpreadsheetExport().write(data.report(user,kind,filter)),"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","nongsan-"+safeKind(kind)+".xlsx");}
    @GetMapping("/{resource}/{id}/pdf") ResponseEntity<byte[]> pdf(@AuthenticationPrincipal SessionUser user,@PathVariable String resource,@PathVariable long id){return file(new PdfExport().write(data.document(user,resource,id)),"application/pdf","nongsan-"+safeKind(resource)+"-"+id+".pdf");}
    @GetMapping("/{resource}/{id}/xlsx") ResponseEntity<byte[]> documentSpreadsheet(@AuthenticationPrincipal SessionUser user,@PathVariable String resource,@PathVariable long id){return file(new SpreadsheetExport().write(data.document(user,resource,id)),"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","nongsan-"+safeKind(resource)+"-"+id+".xlsx");}
    private static String safeKind(String value){return value.replaceAll("[^A-Za-z0-9-]","_");}
    private static ResponseEntity<byte[]> file(byte[] bytes,String type,String filename){return ResponseEntity.ok().contentType(MediaType.parseMediaType(type)).cacheControl(CacheControl.noStore()).header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(filename).build().toString()).body(bytes);}
}
