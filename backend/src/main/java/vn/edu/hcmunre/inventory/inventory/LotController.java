package vn.edu.hcmunre.inventory.inventory;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.PageResponse;

@RestController @RequestMapping("/api/v1/lots")
public class LotController {
    private final LotService lots;
    public LotController(LotService lots){this.lots=lots;}
    @GetMapping PageResponse<Map<String,Object>> list(@AuthenticationPrincipal SessionUser user,@RequestParam String warehouseId,@RequestParam(required=false) String productId,@RequestParam(required=false) String search,@RequestParam(required=false) String qualityStatus,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return lots.list(user,warehouseId,productId,search,qualityStatus,page,size);}
    @GetMapping("/{id}") Map<String,Object> get(@AuthenticationPrincipal SessionUser user,@PathVariable long id){return lots.get(user,id);}
    @PatchMapping("/{id}/quality") Map<String,Object> change(@AuthenticationPrincipal SessionUser user,@PathVariable long id,@Valid @RequestBody LotService.Change input){return lots.change(user,id,input);}
    @GetMapping("/{id}/quality-history") List<Map<String,Object>> history(@AuthenticationPrincipal SessionUser user,@PathVariable long id){return lots.history(user,id);}
}
