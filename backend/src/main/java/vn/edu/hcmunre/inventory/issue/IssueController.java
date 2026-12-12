package vn.edu.hcmunre.inventory.issue;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.PageResponse;
import vn.edu.hcmunre.inventory.receipt.ReceiptDtos;

@RestController @RequestMapping("/api/v1/issues")
public class IssueController {
    private final IssueService issues;
    private final vn.edu.hcmunre.inventory.inventory.IdempotentDocuments creation;
    public IssueController(IssueService issues,vn.edu.hcmunre.inventory.inventory.IdempotentDocuments creation) {this.issues=issues;this.creation=creation;}
    @GetMapping PageResponse<Map<String,Object>> list(@AuthenticationPrincipal SessionUser user,@RequestParam String warehouseId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,@Valid @ModelAttribute vn.edu.hcmunre.inventory.inventory.DocumentFilter filter) {return issues.list(user,warehouseId,page,size,filter);}
    @GetMapping("/{id}") Map<String,Object> get(@AuthenticationPrincipal SessionUser user,@PathVariable long id) {return issues.get(user,id);}
    @PostMapping ResponseEntity<Map<String,Object>> create(@AuthenticationPrincipal SessionUser user,@RequestHeader(value="Idempotency-Key",required=false) String key,@Valid @RequestBody IssueDtos.Write body) {
        var result=creation.create(vn.edu.hcmunre.inventory.inventory.DocumentRepository.Kind.ISSUE,user,body.warehouseId(),key,body,()->issues.save(user,null,body),id->issues.get(user,id));
        return ResponseEntity.created(URI.create("/api/v1/issues/"+result.document().get("id"))).header("Idempotent-Replayed",Boolean.toString(result.replayed())).body(result.document());
    }
    @PatchMapping("/{id}") Map<String,Object> edit(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody IssueDtos.Write body) {return issues.save(user,id,body);}
    @PostMapping("/fefo-preview") Map<String,Object> preview(@AuthenticationPrincipal SessionUser user,@Valid @RequestBody IssueDtos.Write body) {return issues.preview(user,body);}
    @PostMapping("/{id}/post") Map<String,Object> post(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody ReceiptDtos.Action body) {return issues.action(user,id,body.expectedVersion(),true);}
    @PostMapping("/{id}/cancel") Map<String,Object> cancel(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody ReceiptDtos.Action body) {return issues.action(user,id,body.expectedVersion(),false);}
}
