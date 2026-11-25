package dk.kea.mandatorydb.mysql.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "Rating", uniqueConstraints = @UniqueConstraint(name = "uq_rating_user_movie", columnNames = {"user_id", "movie_id"}))
public class Rating {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rating_id")
    private Integer ratingId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "movie_id", nullable = false)
    private Movie movie;

    @Column(name = "score", nullable = false, precision = 3, scale = 1)
    private BigDecimal score;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    protected Rating() {
    }

    public Rating(AppUser user, Movie movie, BigDecimal score) {
        this.user = user;
        this.movie = movie;
        this.score = score;
    }

    public Integer getRatingId() { return ratingId; }
    public AppUser getUser() { return user; }
    public Movie getMovie() { return movie; }
    public BigDecimal getScore() { return score; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void updateScore(BigDecimal score) {
        this.score = score;
    }
}
