package dk.kea.mandatorydb.mysql.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "Watchlist", uniqueConstraints = @UniqueConstraint(name = "uq_watchlist_user_name", columnNames = {"user_id", "name"}))
public class Watchlist {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "watchlist_id")
    private Integer watchlistId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "is_public", nullable = false)
    private Boolean isPublic;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    protected Watchlist() {
    }

    public Watchlist(AppUser user, String name, String description, boolean isPublic) {
        this.user = user;
        this.name = name;
        this.description = description;
        this.isPublic = isPublic;
    }

    public Integer getWatchlistId() { return watchlistId; }
    public AppUser getUser() { return user; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Boolean getIsPublic() { return isPublic; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void update(String name, String description, Boolean isPublic) {
        this.name = name;
        this.description = description;
        if (isPublic != null) this.isPublic = isPublic;
    }
}
