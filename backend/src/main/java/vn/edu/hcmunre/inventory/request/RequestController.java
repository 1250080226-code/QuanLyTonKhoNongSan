package vn.edu.hcmunre.inventory.request;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.PageResponse;

@RestController @RequestMapping("/api/v1/issue-requests")
public class RequestController {
    private final RequestService requests;
    public RequestController(RequestService requests) {this.requests=requests;}
    @GetMapping PageResponse<Map<String,Object>> list(@AuthenticationPrincipal SessionUser user,@RequestParam String warehouseId,@RequestParam(required=false) String status,
        @RequestParam(required=false) String search,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {return requests.list(user,warehouseId,status,search,page,size);}
    @GetMapping("/{id}") Map<String,Object> get(@AuthenticationPrincipal SessionUser user,@PathVariable long id) {return requests.get(user,id);}
    @PostMapping ResponseEntity<Map<String,Object>> create(@AuthenticationPrincipal SessionUser user,@Valid @RequestBody RequestDtos.Write body) {
        var result=requests.create(user,body);return ResponseEntity.created(URI.create("/api/v1/issue-requests/"+result.get("id"))).body(result);
    }
    @PostMapping("/{id}/approve") Map<String,Object> approve(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody RequestDtos.Approve body) {return requests.approve(user,id,body);}
    @PostMapping("/{id}/reject") Map<String,Object> reject(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody RequestDtos.Reason body) {return requests.reject(user,id,body);}
    @PostMapping("/{id}/cancel") Map<String,Object> cancel(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody RequestDtos.Reason body) {return requests.cancel(user,id,body);}
    @PostMapping("/{id}/issue") Map<String,Object> issue(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody RequestDtos.CreateIssue body) {return requests.createIssue(user,id,body);}
    @PostMapping("/{id}/payment") Map<String,Object> payment(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody RequestDtos.Payment body) {return requests.confirmPayment(user,id,body);}
    @PostMapping("/{id}/complete") Map<String,Object> complete(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody RequestDtos.Action body) {return requests.complete(user,id,body);}
}
