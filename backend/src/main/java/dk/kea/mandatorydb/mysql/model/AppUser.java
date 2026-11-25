package dk.kea.mandatorydb.mysql.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "AppUser")
public class AppUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Integer userId;

    @Column(name = "username", nullable = false, length = 50, unique = true)
    private String username;

    @Column(name = "email", nullable = false, length = 150, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "is_active", nullable = false)
    private Boolean active;

    @Column(name = "app_role", nullable = false, columnDefinition = "ENUM('USER','ADMIN')")
    private String role = "USER";

    protected AppUser() {
    }
}
