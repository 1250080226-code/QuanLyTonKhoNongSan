package vn.edu.hcmunre.inventory.quality;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.PageResponse;

@RestController @RequestMapping("/api/v1/quality-checks")
public class QualityController {
    private final QualityService quality;
    public QualityController(QualityService quality) {this.quality=quality;}
    @GetMapping PageResponse<Map<String,Object>> list(@AuthenticationPrincipal SessionUser user,@RequestParam String warehouseId,@RequestParam(required=false) String lotId,
        @RequestParam(required=false) String checkType,@RequestParam(required=false) String result,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {return quality.list(user,warehouseId,lotId,checkType,result,page,size);}
    @GetMapping("/{id}") Map<String,Object> get(@AuthenticationPrincipal SessionUser user,@PathVariable long id) {return quality.get(user,id);}
    @PostMapping ResponseEntity<Map<String,Object>> create(@AuthenticationPrincipal SessionUser user,@Valid @RequestBody QualityDtos.Write body) {
        var result=quality.create(user,body);return ResponseEntity.created(URI.create("/api/v1/quality-checks/"+result.get("id"))).body(result);
    }
    @GetMapping("/schedule") List<Map<String,Object>> schedule(@AuthenticationPrincipal SessionUser user,@RequestParam String warehouseId) {return quality.schedule(user,warehouseId);}
    @GetMapping("/intervals") List<Map<String,Object>> intervals(@AuthenticationPrincipal SessionUser user) {return quality.intervals(user);}
    @PatchMapping("/intervals/{categoryId}") List<Map<String,Object>> interval(@AuthenticationPrincipal SessionUser user,@PathVariable long categoryId,@Valid @RequestBody QualityDtos.Interval body) {return quality.interval(user,categoryId,body);}
    @GetMapping("/summary") Map<String,Object> summary(@AuthenticationPrincipal SessionUser user,@RequestParam String warehouseId,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to) {return quality.summary(user,warehouseId,from,to);}
}
