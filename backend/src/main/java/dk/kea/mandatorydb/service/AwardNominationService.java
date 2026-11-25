package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.awardnomination.AwardNominationRequest;
import dk.kea.mandatorydb.dto.awardnomination.AwardNominationResponse;
import dk.kea.mandatorydb.mysql.model.AwardNomination;
import dk.kea.mandatorydb.repository.AwardNominationRepository;
import dk.kea.mandatorydb.repository.AwardRepository;
import dk.kea.mandatorydb.mysql.repository.JpaMovieRepository;
import dk.kea.mandatorydb.repository.PersonRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Profile("mysql")
public class AwardNominationService {
    private final AwardNominationRepository nominationRepository;
    private final AwardRepository awardRepository;
    private final JpaMovieRepository movieRepository;
    private final PersonRepository personRepository;

    public AwardNominationService(AwardNominationRepository nominationRepository, AwardRepository awardRepository,
                                  JpaMovieRepository movieRepository, PersonRepository personRepository) {
        this.nominationRepository = nominationRepository;
        this.awardRepository = awardRepository;
        this.movieRepository = movieRepository;
        this.personRepository = personRepository;
    }

    @Transactional
    public AwardNominationResponse createNomination(AwardNominationRequest request) {
        validateRequest(request);
        var award = findAward(request.awardId());
        var movie = findMovie(request.movieId());
        var person = findPerson(request.personId());
        AwardNomination nomination = new AwardNomination(award, movie, person, request.category().trim(),
                request.awardYear(), Boolean.TRUE.equals(request.winner()));
        return toResponse(nominationRepository.saveAndFlush(nomination));
    }

    @Transactional
    public AwardNominationResponse updateNomination(int nominationId, AwardNominationRequest request) {
        validateRequest(request);
        AwardNomination nomination = nominationRepository.findById(nominationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nomination not found"));
        nomination.update(findAward(request.awardId()), findMovie(request.movieId()), findPerson(request.personId()),
                request.category().trim(), request.awardYear(), Boolean.TRUE.equals(request.winner()));
        return toResponse(nominationRepository.saveAndFlush(nomination));
    }

    @Transactional
    public void deleteNomination(int nominationId) {
        AwardNomination nomination = nominationRepository.findById(nominationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nomination not found"));
        nominationRepository.delete(nomination);
    }

    @Transactional(readOnly = true)
    public AwardNominationResponse getNomination(int nominationId) {
        return nominationRepository.findById(nominationId).map(AwardNominationService::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nomination not found"));
    }

    @Transactional(readOnly = true)
    public List<AwardNominationResponse> getAwardNominations(final int awardId, final int year, final int page, final int size) {
        validateYear(year);
        if (!awardRepository.existsById(awardId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Award not found");
        }
        return nominationRepository.findByAwardAwardIdAndAwardYearOrderByCategoryAscNominationIdAsc(awardId, year, Pagination.of(page, size))
                .stream().map(AwardNominationService::toResponse).toList();
    }

    private static void validateRequest(AwardNominationRequest request) {
        if (request == null || request.awardId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Award ID is required");
        }
        if ((request.movieId() == null && request.personId() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A movie, person, or both must be nominated");
        }
        if (request.category() == null || request.category().trim().isEmpty()
                || request.category().trim().length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category must contain 1 to 150 characters");
        }
        if (request.awardYear() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Award year is required");
        }
        validateYear(request.awardYear());
    }

    private static void validateYear(int year) {
        if (year < 1900 || year > 2100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Award year must be between 1900 and 2100");
        }
    }

    private dk.kea.mandatorydb.mysql.model.Award findAward(int awardId) {
        return awardRepository.findById(awardId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Award not found"));
    }

    private dk.kea.mandatorydb.mysql.model.Movie findMovie(Integer movieId) {
        return movieId == null ? null : movieRepository.findById(movieId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found"));
    }

    private dk.kea.mandatorydb.mysql.model.Person findPerson(Integer personId) {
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
