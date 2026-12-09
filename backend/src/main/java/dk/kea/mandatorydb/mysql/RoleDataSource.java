package dk.kea.mandatorydb.mysql;

import java.sql.Connection;
import java.sql.SQLException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
@Profile("mysql")
class RoleDataSource extends DriverManagerDataSource {

    private static final SimpleGrantedAuthority ADMIN =
            new SimpleGrantedAuthority("ROLE_ADMIN");

    private final String adminUser;
    private final String adminPassword;

    RoleDataSource(
            @Value("${spring.datasource.url}") String url,
            @Value("${spring.datasource.username}") String user,
            @Value("${spring.datasource.password}") String password,
            @Value("${spring.datasource.admin-username}") String adminUser,
            @Value("${spring.datasource.admin-password}") String adminPassword) {
        super(url, user, password);
        this.adminUser = adminUser;
        this.adminPassword = adminPassword;
    }

    @Override
    public Connection getConnection() throws SQLException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getAuthorities().contains(ADMIN)) {
            return getConnection(adminUser, adminPassword);
        }
        return super.getConnection();
    }
}
