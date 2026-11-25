package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.casting.CastCreditResponse;
import dk.kea.mandatorydb.dto.casting.CastCreditRequest;
import dk.kea.mandatorydb.dto.casting.BillingOrderRequest;
import dk.kea.mandatorydb.mysql.model.MovieCharacterCasting;
import dk.kea.mandatorydb.repository.MovieCharacterRepository;
import dk.kea.mandatorydb.repository.MovieCharacterCastingRepository;
import dk.kea.mandatorydb.mysql.repository.JpaMovieRepository;
import dk.kea.mandatorydb.repository.PersonRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Profile("mysql")
public class CastingService {
    private final MovieCharacterCastingRepository castingRepository;
    private final JpaMovieRepository movieRepository;
    private final MovieCharacterRepository characterRepository;
    private final PersonRepository personRepository;

    public CastingService(MovieCharacterCastingRepository castingRepository, JpaMovieRepository movieRepository,
                          MovieCharacterRepository characterRepository, PersonRepository personRepository) {
        this.castingRepository = castingRepository;
        this.movieRepository = movieRepository;
        this.characterRepository = characterRepository;
        this.personRepository = personRepository;
    }

    @Transactional
    public CastCreditResponse addCredit(int movieId, CastCreditRequest request) {
        validateRequest(request);
        var movie = movieRepository.findById(movieId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found"));
        var character = characterRepository.findById(request.characterId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Character not found"));
        var person = personRepository.findById(request.personId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Person not found"));
        try {
            MovieCharacterCasting credit = castingRepository.saveAndFlush(
                    new MovieCharacterCasting(movie, character, person, request.billingOrder()));
            return toResponse(credit);
        } catch (DataIntegrityViolationException exception) {
            if (isDuplicateCredit(exception)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This cast credit already exists", exception);
            }
            throw exception;
        }
    }

    @Transactional
    public CastCreditResponse updateBillingOrder(int movieId, int characterId, int personId, BillingOrderRequest request) {
        if (request == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Billing order request is required");
        validateBillingOrder(request.billingOrder());
        MovieCharacterCasting credit = findCredit(movieId, characterId, personId);
        credit.setBillingOrder(request.billingOrder());
        return toResponse(castingRepository.saveAndFlush(credit));
    }

    @Transactional
    public void deleteCredit(int movieId, int characterId, int personId) {
        castingRepository.delete(findCredit(movieId, characterId, personId));
    }

    @Transactional(readOnly = true)
    public List<CastCreditResponse> getCast(final int movieId, final int page, final int size) {
        if (!movieRepository.existsById(movieId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
        return castingRepository.findCastByMovieId(movieId, Pagination.of(page, size)).stream()
                .map(credit -> new CastCreditResponse(credit.getPersonId(), credit.getFirstName(), credit.getLastName(),
                        credit.getCharacterId(), credit.getCharacterName(), credit.getBillingOrder()))
                .toList();
    }

    private MovieCharacterCasting findCredit(int movieId, int characterId, int personId) {
        return castingRepository.findById(new MovieCharacterCasting.Id(movieId, characterId, personId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cast credit not found"));
    }

    private static CastCreditResponse toResponse(MovieCharacterCasting credit) {
        return new CastCreditResponse(credit.getPerson().getPersonId(), credit.getPerson().getFirstName(),
                credit.getPerson().getLastName(), credit.getCharacter().getCharacterId(),
                credit.getCharacter().getName(), credit.getBillingOrder());
    }

    private static void validateRequest(CastCreditRequest request) {
        if (request == null || request.personId() == null || request.characterId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Person and character IDs are required");
        }
        validateBillingOrder(request.billingOrder());
    }

    private static void validateBillingOrder(Integer billingOrder) {
        if (billingOrder != null && billingOrder < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Billing order must be a positive integer");
        }
    }

    private static boolean isDuplicateCredit(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null && (message.contains("Duplicate entry") || message.contains("PRIMARY"))) return true;
        }
        return false;
    }
}
