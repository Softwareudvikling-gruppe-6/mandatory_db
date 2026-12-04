package dk.kea.mandatorydb.mysql.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(name = "Review", uniqueConstraints = @UniqueConstraint(name = "uq_review_user_movie", columnNames = {"user_id", "movie_id"}))
public class Review {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "review_id")
    private Integer reviewId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "movie_id", nullable = false)
    private Movie movie;

    @Column(name = "title", length = 150)
    private String title;

    @Column(name = "review_text", nullable = false, columnDefinition = "TEXT")
    private String reviewText;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Generated(event = EventType.UPDATE)
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "contains_spoilers", nullable = false)
    private Boolean containsSpoilers;

    protected Review() {
    }

    public Review(AppUser user, Movie movie, String title, String reviewText, boolean containsSpoilers) {
        this.user = user;
        this.movie = movie;
        this.title = title;
        this.reviewText = reviewText;
        this.containsSpoilers = containsSpoilers;
    }

    public Integer getReviewId() { return reviewId; }
    public AppUser getUser() { return user; }
    public Movie getMovie() { return movie; }
    public String getTitle() { return title; }
    public String getReviewText() { return reviewText; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public Boolean getContainsSpoilers() { return containsSpoilers; }

    public void update(String title, String reviewText, boolean containsSpoilers) {
        this.title = title;
        this.reviewText = reviewText;
        this.containsSpoilers = containsSpoilers;
    }
}
