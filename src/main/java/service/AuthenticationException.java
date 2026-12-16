package service;

/**
 * Unchecked exception thrown when a login attempt fails
 * (empty fields, unknown username or wrong password).
 * <p>
 * Its message is meant to be shown to the user as it is.
 */
public class AuthenticationException extends RuntimeException {

    /**
     * Creates the exception with a message for the user.
     *
     * @param message the message explaining why the login failed
     */
    public AuthenticationException(String message) {
        super(message);
    }
}
