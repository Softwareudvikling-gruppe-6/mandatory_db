package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mysql.model.Movie;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;

public interface JpaMovieRepository extends JpaRepository<Movie, Integer> {

    Page<Movie> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    Page<Movie> findByReleaseDateBetween(LocalDate startDate, LocalDate endDate, Pageable pageable);

    Page<Movie> findByTitleContainingIgnoreCaseAndReleaseDateBetween(String title, LocalDate startDate, LocalDate endDate, Pageable pageable);
}
