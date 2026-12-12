package vn.edu.hcmunre.inventory.report;

import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.auth.SessionUser;

@RestController @RequestMapping("/api/v1/reports")
public class ReportController {
    private final ReportService reports;
    public ReportController(ReportService reports){this.reports=reports;}
    @GetMapping("/inventory") Map<String,Object> inventory(@AuthenticationPrincipal SessionUser user,@Valid @ModelAttribute ReportFilter filter){return reports.inventory(user,filter,false);}
    @GetMapping("/expiry") Map<String,Object> expiry(@AuthenticationPrincipal SessionUser user,@Valid @ModelAttribute ReportFilter filter){return reports.inventory(user,filter,true);}
    @GetMapping("/low-stock") Map<String,Object> low(@AuthenticationPrincipal SessionUser user,@Valid @ModelAttribute ReportFilter filter){return reports.lowStock(user,filter);}
    @GetMapping("/dashboard") Map<String,Object> dashboard(@AuthenticationPrincipal SessionUser user,@Valid @ModelAttribute ReportFilter filter){return reports.dashboard(user,filter);}
    @GetMapping("/period") Map<String,Object> period(@AuthenticationPrincipal SessionUser user,@Valid @ModelAttribute ReportFilter filter){return reports.period(user,filter);}
    @GetMapping("/losses") Map<String,Object> losses(@AuthenticationPrincipal SessionUser user,@Valid @ModelAttribute ReportFilter filter){return reports.losses(user,filter);}
}
