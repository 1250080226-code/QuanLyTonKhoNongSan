package vn.edu.hcmunre.inventory.receipt;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.PageResponse;

@RestController @RequestMapping("/api/v1/receipts")
public class ReceiptController {
    private final ReceiptService receipts;
    private final vn.edu.hcmunre.inventory.inventory.IdempotentDocuments creation;
    public ReceiptController(ReceiptService receipts,vn.edu.hcmunre.inventory.inventory.IdempotentDocuments creation) { this.receipts=receipts;this.creation=creation; }
    @GetMapping PageResponse<Map<String,Object>> list(@AuthenticationPrincipal SessionUser user,@RequestParam String warehouseId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,@Valid @ModelAttribute vn.edu.hcmunre.inventory.inventory.DocumentFilter filter) {return receipts.list(user,warehouseId,page,size,filter);}
    @GetMapping("/{id}") Map<String,Object> get(@AuthenticationPrincipal SessionUser user,@PathVariable long id) {return receipts.get(user,id);}
    @PostMapping ResponseEntity<Map<String,Object>> create(@AuthenticationPrincipal SessionUser user,@RequestHeader(value="Idempotency-Key",required=false) String key,@Valid @RequestBody ReceiptDtos.Write body) {
        var result=creation.create(vn.edu.hcmunre.inventory.inventory.DocumentRepository.Kind.RECEIPT,user,body.warehouseId(),key,body,()->receipts.save(user,null,body),id->receipts.get(user,id));
        return ResponseEntity.created(URI.create("/api/v1/receipts/"+result.document().get("id"))).header("Idempotent-Replayed",Boolean.toString(result.replayed())).body(result.document());
    }
    @PatchMapping("/{id}") Map<String,Object> edit(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody ReceiptDtos.Write body) {return receipts.save(user,id,body);}
    @PostMapping("/{id}/post") Map<String,Object> post(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody ReceiptDtos.Action body) {return receipts.action(user,id,body.expectedVersion(),true);}
    @PostMapping("/{id}/cancel") Map<String,Object> cancel(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody ReceiptDtos.Action body) {return receipts.action(user,id,body.expectedVersion(),false);}
}
