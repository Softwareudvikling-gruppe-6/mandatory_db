package dk.kea.mandatorydb.exception;

public class DuplicateUserException extends RuntimeException {

    public DuplicateUserException() {
        super();
    }

    public DuplicateUserException(Throwable cause) {
        super(cause);
    }
}
