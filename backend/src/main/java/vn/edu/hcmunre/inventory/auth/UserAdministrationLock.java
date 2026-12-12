package vn.edu.hcmunre.inventory.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class UserAdministrationLock {
    private final JdbcTemplate jdbc;
    public UserAdministrationLock(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public void acquire() {
        jdbc.queryForObject("SELECT COUNT(*) FROM dbo.nguoi_dung",Integer.class);
        Integer result=jdbc.queryForObject("DECLARE @r int; EXEC @r=sys.sp_getapplock @Resource='inventory:user-administration',@LockMode='Exclusive',@LockOwner='Transaction',@LockTimeout=3000; SELECT @r;",Integer.class);
        if(result==null||result<0)throw new vn.edu.hcmunre.inventory.common.ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,"USER_ADMIN_BUSY","Tài khoản đang được cập nhật. Vui lòng thử lại.");
    }
}
