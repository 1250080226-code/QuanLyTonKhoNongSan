package vn.edu.hcmunre.inventory.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="app.bootstrap.enabled", havingValue="true")
public class BootstrapAdministrator implements ApplicationRunner {
    private final UserAdminService users;
    private final String username;
    private final String password;
    public BootstrapAdministrator(UserAdminService users, @Value("${app.bootstrap.username}") String username,
                                  @Value("${app.bootstrap.password}") String password) {
        this.users = users; this.username = username; this.password = password;
    }
    @Override public void run(ApplicationArguments arguments) { users.bootstrap(username, password); }
}
