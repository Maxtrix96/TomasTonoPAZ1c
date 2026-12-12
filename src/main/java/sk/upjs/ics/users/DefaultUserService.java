package sk.upjs.ics.users;

import org.mindrot.jbcrypt.BCrypt;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.UnauthorizedException;

import java.util.Objects;

/**
 * Predvolena implementacia UserService.
 * Pracuje nad rozhranim UserDao, takze je nezavisla od sposobu ulozenia dat.
 */
public class DefaultUserService implements UserService {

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
        if (userWithoutPasswordHash.email() == null || userWithoutPasswordHash.email().isBlank()
                || !userWithoutPasswordHash.email().contains("@")) {
            throw new BadRequestException("Valid email is required for registration");
        }
        validateRawPassword(rawPassword);

        // BCrypt automaticky vygeneruje nahodny salt a ulozi ho sucastou hashu
        String passwordHash = BCrypt.hashpw(rawPassword, BCrypt.gensalt());
        var userToCreate = userWithoutPasswordHash
                .withId(null)
                .withPasswordHash(passwordHash)
                .withActive(true)
                .withEmail(userWithoutPasswordHash.email().trim());

        return userDao.create(userToCreate);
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
        String normalizedEmail = (email == null || email.isBlank()) ? null : email.trim();
        if (normalizedEmail != null && !normalizedEmail.contains("@")) {
            throw new BadRequestException("Valid email is required");
        }
        var walkIn = new User(
                null,
                null,
                firstName,
                lastName,
                User.Role.CUSTOMER,
                true,
                normalizedEmail,
                phone == null || phone.isBlank() ? null : phone.trim(),
                street,
                postalCode,
                houseNumber,
                city,
                countryId
        );
        return userDao.create(walkIn);
    }

    @Override
    public User authenticate(String email, String rawPassword) throws UnauthorizedException {
        if (email == null || email.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            throw new UnauthorizedException("Invalid email or password");
        }

        User user;
        try {
            user = userDao.findByEmail(email.trim());
        } catch (NotFoundException e) {
            throw new UnauthorizedException("Invalid email or password");
        }

        if (!user.active() || user.passwordHash() == null) {
            throw new UnauthorizedException("Account is inactive or does not have a password");
        }

        if (!BCrypt.checkpw(rawPassword, user.passwordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }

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
        if (user.passwordHash() == null || oldRawPassword == null
                || !BCrypt.checkpw(oldRawPassword, user.passwordHash())) {
            throw new UnauthorizedException("Current password is incorrect");
        }

        String newHash = BCrypt.hashpw(newRawPassword, BCrypt.gensalt());
        return userDao.update(user.withPasswordHash(newHash));
    }

    private static void validateRawPassword(String rawPassword) throws BadRequestException {
        if (rawPassword == null || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new BadRequestException("Password must have at least " + MIN_PASSWORD_LENGTH + " characters");
        }
    }
}
