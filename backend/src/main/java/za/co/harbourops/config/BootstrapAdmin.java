package za.co.harbourops.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import za.co.harbourops.auth.AppUser;
import za.co.harbourops.auth.AppUserRepository;
import za.co.harbourops.auth.UserRole;

@Configuration
public class BootstrapAdmin {
    @Bean
    CommandLineRunner createLocalAdmin(AppUserRepository users,
                                       PasswordEncoder encoder,
                                       @Value("${app.bootstrap-admin.email}") String email,
                                       @Value("${app.bootstrap-admin.password}") String password) {
        return args -> {
            if (users.findByEmailIgnoreCase(email).isEmpty()) {
                AppUser admin = new AppUser();
                admin.setEmail(email.toLowerCase());
                admin.setPasswordHash(encoder.encode(password));
                admin.setRole(UserRole.ADMIN);
                users.save(admin);
            }
        };
    }
}
