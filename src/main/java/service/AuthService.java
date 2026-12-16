package service;

import controller.MessageAlert;
import domain.User;
import repository.UserDbRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Service that authenticates users by username and password.
 * <p>
 * Passwords are never stored in plain text: the database keeps the SHA-256 hash
 * of each password, as 64 lowercase hexadecimal characters, and a login compares
 * the hash of the typed password with the stored one.
 */
public class AuthService {
    private final UserDbRepository userRepo;

    /**
     * Creates the service.
     *
     * @param userRepo the repository used to find users by username
     */
    public AuthService(UserDbRepository userRepo) {
        this.userRepo = userRepo;
    }

    /**
     * Checks the given credentials and returns the matching user.
     * <p>
     * The same message is used for an unknown username and for a wrong password,
     * so that the login window does not reveal which usernames exist.
     *
     * @param username the typed username
     * @param password the typed password, in plain text
     * @return the authenticated user
     * @throws AuthenticationException if a field is empty, the username does not exist
     *                                 or the password is wrong
     */
    public User login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new AuthenticationException("Introduceti username-ul si parola!");
        }

        Optional<User> found = userRepo.findByUsername(username.trim());

        if (found.isEmpty() || !hash(password).equals(found.get().getPassword())) {
            throw new AuthenticationException("Username sau parola gresita!");
        }

        return found.get();
    }

    /**
     * Computes the SHA-256 hash of a password, as 64 lowercase hexadecimal characters.
     * <p>
     * The result is the same as PostgreSQL's
     * {@code encode(sha256(convert_to(password, 'UTF8')), 'hex')} used in {@code sql/lab9_auth.sql}.
     *
     * @param password the password in plain text
     * @return the hexadecimal SHA-256 hash
     */
    public static String hash(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
