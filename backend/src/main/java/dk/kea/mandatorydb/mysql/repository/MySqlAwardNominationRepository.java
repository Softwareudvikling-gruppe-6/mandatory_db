package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.dto.awardnomination.AwardNominationResponse;
import dk.kea.mandatorydb.mysql.model.Award;
import dk.kea.mandatorydb.mysql.model.AwardNomination;
import dk.kea.mandatorydb.mysql.model.Movie;
import dk.kea.mandatorydb.mysql.model.Person;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.repository.AwardNominationRepository;
import dk.kea.mandatorydb.repository.AwardRepository;
import dk.kea.mandatorydb.service.Pagination;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Repository
@Profile("mysql")
public class MySqlAwardNominationRepository implements AwardNominationRepository, AwardRepository {
    private final JpaAwardNominationRepository nominationRepository;
    private final JpaAwardRepository awardRepository;
    private final JpaMovieRepository movieRepository;
    private final JpaPersonRepository personRepository;

    public MySqlAwardNominationRepository(JpaAwardNominationRepository nominationRepository, JpaAwardRepository awardRepository,
                                     JpaMovieRepository movieRepository, JpaPersonRepository personRepository) {
        this.nominationRepository = nominationRepository;
        this.awardRepository = awardRepository;
        this.movieRepository = movieRepository;
        this.personRepository = personRepository;
    }

    @Override
    @Transactional
    public int save(AwardDocument award) {
        return awardRepository.saveAndFlush(new Award(award.name(), award.organization())).getAwardId();
    }

    @Override
    @Transactional
    public AwardNominationResponse create(Nomination request) {
        var award = findAward(request.awardId());
        var movie = findMovie(request.movieId());
        var person = findPerson(request.personId());
        AwardNomination nomination = new AwardNomination(award, movie, person, request.category(),
                request.awardYear(), request.winner());
        return toResponse(nominationRepository.saveAndFlush(nomination));
    }

    @Override
    @Transactional
    public AwardNominationResponse update(int nominationId, Nomination request) {
        AwardNomination nomination = nominationRepository.findById(nominationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nomination not found"));
        nomination.update(findAward(request.awardId()), findMovie(request.movieId()), findPerson(request.personId()),
                request.category(), request.awardYear(), request.winner());
        return toResponse(nominationRepository.saveAndFlush(nomination));
    }

    @Override
    @Transactional
    public void delete(int nominationId) {
        AwardNomination nomination = nominationRepository.findById(nominationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nomination not found"));
        nominationRepository.delete(nomination);
    }

    @Override
    @Transactional(readOnly = true)
    public AwardNominationResponse findById(int nominationId) {
        return nominationRepository.findById(nominationId).map(MySqlAwardNominationRepository::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nomination not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AwardNominationResponse> findByAwardAndYear(int awardId, int year, int page, int size) {
        if (!awardRepository.existsById(awardId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Award not found");
        }
        return nominationRepository.findByAwardAwardIdAndAwardYearOrderByCategoryAscNominationIdAsc(awardId, year,
                Pagination.of(page, size)).stream().map(MySqlAwardNominationRepository::toResponse).toList();
    }

    private Award findAward(int awardId) {
        return awardRepository.findById(awardId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Award not found"));
    }

    private Movie findMovie(Integer movieId) {
        return movieId == null ? null : movieRepository.findById(movieId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found"));
    }

    private Person findPerson(Integer personId) {
        return personId == null ? null : personRepository.findById(personId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Person not found"));
    }

    private static AwardNominationResponse toResponse(AwardNomination nomination) {
        var movie = nomination.getMovie();
        var person = nomination.getPerson();
        return new AwardNominationResponse(nomination.getNominationId(), nomination.getAward().getAwardId(),
                nomination.getAward().getName(), nomination.getCategory(), nomination.getAwardYear(), nomination.getWinner(),
                movie == null ? null : movie.getMovieId(), movie == null ? null : movie.getTitle(),
                person == null ? null : person.getPersonId(), person == null ? null : person.getFirstName(),
                person == null ? null : person.getLastName());
    }
}
