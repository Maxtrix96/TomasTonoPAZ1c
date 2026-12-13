package sk.upjs.ics.users;

import org.mindrot.jbcrypt.BCrypt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.UnauthorizedException;

import java.util.Locale;
import java.util.Objects;

/**
 * Predvolena implementacia UserService.
 * Pracuje nad rozhranim UserDao, takze je nezavisla od sposobu ulozenia dat.
 * Heslo ani jeho hash sa nikdy nedrzia v entite User a nikdy sa neloguju osobne udaje (9. a 10. prednaska).
 */
public class DefaultUserService implements UserService {

    private static final Logger logger = LoggerFactory.getLogger(DefaultUserService.class);
    private static final int MIN_PASSWORD_LENGTH = 6;

    private final UserDao userDao;

    public DefaultUserService(UserDao userDao) {
        this.userDao = Objects.requireNonNull(userDao);
    }

    @Override
    public User register(User userWithoutPasswordHash, String rawPassword)
            throws BadRequestException, NotFoundException {
        if (userWithoutPasswordHash == null) {
            throw new BadRequestException("User cannot be null");
        }
        String normalizedEmail = normalizeEmail(userWithoutPasswordHash.email());
        if (!isValidEmail(normalizedEmail)) {
            throw new BadRequestException("Valid email is required for registration");
        }
        validateRawPassword(rawPassword);

        // BCrypt automaticky vygeneruje nahodny salt a ulozi ho sucastou hashu
        String passwordHash = BCrypt.hashpw(rawPassword, BCrypt.gensalt());
        var userToCreate = userWithoutPasswordHash
                .withId(null)
                .withActive(true)
                .withEmail(normalizedEmail);

        var created = userDao.create(userToCreate);
        userDao.updatePasswordHash(created.id(), passwordHash);
        logger.info("Registered new user id={} role={}", created.id(), created.role());
        return created;
    }

    @Override
    public User createWalkInCustomer(
            String firstName,
            String lastName,
            String email,
            String phone,
            String street,
            String postalCode,
            String houseNumber,
            String city,
            Long countryId
    ) throws BadRequestException, NotFoundException {
        String normalizedEmail = normalizeEmail(email);
        String normalizedPhone = (phone == null || phone.isBlank()) ? null : phone.trim();
        if (normalizedEmail == null && normalizedPhone == null) {
            throw new BadRequestException("Walk-in customer must have at least a phone number or an email");
        }
        if (normalizedEmail != null && !isValidEmail(normalizedEmail)) {
            throw new BadRequestException("Valid email is required");
        }
        var walkIn = new User(
                null,
                firstName,
                lastName,
                User.Role.CUSTOMER,
                true,
                normalizedEmail,
                normalizedPhone,
                street,
                postalCode,
                houseNumber,
                city,
                countryId
        );
        var created = userDao.create(walkIn);
        logger.info("Created walk-in customer id={}", created.id());
        return created;
    }

    @Override
    public User authenticate(String email, String rawPassword) throws UnauthorizedException {
        String normalizedEmail = normalizeEmail(email);
        if (normalizedEmail == null || rawPassword == null || rawPassword.isBlank()) {
            throw new UnauthorizedException("Invalid email or password");
        }

        User user;
        String storedHash;
        try {
            user = userDao.findByEmail(normalizedEmail);
            storedHash = userDao.findPasswordHashById(user.id());
        } catch (NotFoundException e) {
            logger.warn("Failed login attempt: unknown account");
            throw new UnauthorizedException("Invalid email or password");
        }

        if (!user.active() || storedHash == null) {
            logger.warn("Failed login attempt for inactive or walk-in user id={}", user.id());
            throw new UnauthorizedException("Account is inactive or does not have a password");
        }

        if (!BCrypt.checkpw(rawPassword, storedHash)) {
            logger.warn("Failed login attempt: invalid password for user id={}", user.id());
            throw new UnauthorizedException("Invalid email or password");
        }

        logger.info("Authenticated user id={} role={}", user.id(), user.role());
        return user;
    }

    @Override
    public User changePassword(Long userId, String oldRawPassword, String newRawPassword)
            throws BadRequestException, NotFoundException, UnauthorizedException {
        if (userId == null) {
            throw new BadRequestException("User id cannot be null");
        }
        validateRawPassword(newRawPassword);

        var user = userDao.findById(userId);
        if (!user.active()) {
            throw new UnauthorizedException("Account is inactive");
        }
        String storedHash = userDao.findPasswordHashById(userId);
        if (storedHash == null || oldRawPassword == null
                || !BCrypt.checkpw(oldRawPassword, storedHash)) {
            logger.warn("Failed password change for user id={}", userId);
            throw new UnauthorizedException("Current password is incorrect");
        }

        String newHash = BCrypt.hashpw(newRawPassword, BCrypt.gensalt());
        userDao.updatePasswordHash(userId, newHash);
        logger.info("Password changed for user id={}", userId);
        return userDao.findById(userId);
    }

    /**
     * Zjednoti format emailu na male pismena bez okrajovych medzier (prevencia case-sensitive duplicit v PostgreSQL).
     */
    public static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Zakladna kontrola formatu emailu (znaky pred aj za '@', bez medzier, prave jedno '@').
     */
    public static boolean isValidEmail(String normalizedEmail) {
        if (normalizedEmail == null || normalizedEmail.contains(" ")) {
            return false;
        }
        int atIdx = normalizedEmail.indexOf('@');
        return atIdx > 0
                && atIdx < normalizedEmail.length() - 1
                && normalizedEmail.indexOf('@', atIdx + 1) == -1;
    }

    private static void validateRawPassword(String rawPassword) throws BadRequestException {
        if (rawPassword == null || rawPassword.isBlank() || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new BadRequestException("Password must have at least " + MIN_PASSWORD_LENGTH + " characters");
        }
    }
}
