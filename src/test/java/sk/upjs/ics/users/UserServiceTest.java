package sk.upjs.ics.users;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.UnauthorizedException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit testy pre biznis logiku v DefaultUserService (nad MemoryUserDao bez Dockera).
 */
class UserServiceTest {

    private UserDao userDao;
    private UserService userService;
    private Long slovakiaId;

    @BeforeEach
    void setUp() {
        userDao = new MemoryUserDao();
        userService = new DefaultUserService(userDao);
        slovakiaId = userDao.findAllCountries().entrySet().stream()
                .filter(e -> "Slovakia".equals(e.getValue()))
                .map(java.util.Map.Entry::getKey)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void registerAuthenticateAndChangePasswordWorkCorrectly() throws Exception {
        var newUser = new User(
                null, null, "Tomas", "Vavercak", User.Role.CUSTOMER, true,
                "tomas@shic.sk", "+421900123456",
                "Jesenna", "04001", "5", "Kosice", slovakiaId
        );

        var registered = userService.register(newUser, "tajneHeslo123");
        assertNotNull(registered.id());
        assertNotNull(registered.passwordHash());
        assertNotEquals("tajneHeslo123", registered.passwordHash(), "heslo musi byt zahashovane cez BCrypt");

        // uspesne prihlasenie
        var loggedIn = userService.authenticate("tomas@shic.sk", "tajneHeslo123");
        assertEquals(registered, loggedIn);

        // zle heslo alebo neexistujuci email -> UnauthorizedException
        assertThrows(UnauthorizedException.class, () -> userService.authenticate("tomas@shic.sk", "zleHeslo"));
        assertThrows(UnauthorizedException.class, () -> userService.authenticate("nikto@shic.sk", "tajneHeslo123"));

        // zmena hesla
        userService.changePassword(registered.id(), "tajneHeslo123", "noveHeslo456");
        assertThrows(UnauthorizedException.class, () -> userService.authenticate("tomas@shic.sk", "tajneHeslo123"));
        assertEquals(registered.id(), userService.authenticate("tomas@shic.sk", "noveHeslo456").id());
        assertThrows(UnauthorizedException.class,
                () -> userService.changePassword(registered.id(), "zleStare", "dalsieHeslo"));

        // deaktivovany ucet sa nesmie prihlasit
        userDao.deactivate(registered.id());
        assertThrows(UnauthorizedException.class, () -> userService.authenticate("tomas@shic.sk", "noveHeslo456"));
    }

    @Test
    void registerRejectsInvalidEmailOrShortPassword() {
        var badEmailUser = new User(
                null, null, "Jano", "Test", User.Role.CUSTOMER, true,
                "niejeemail", null, "Hlavna", "04001", "1", "Kosice", slovakiaId
        );
        assertThrows(BadRequestException.class, () -> userService.register(badEmailUser, "heslo123"));

        var okEmailUser = badEmailUser.withEmail("jano@shic.sk");
        assertThrows(BadRequestException.class, () -> userService.register(okEmailUser, "123"));
        assertThrows(BadRequestException.class, () -> userService.register(okEmailUser, null));
    }

    @Test
    void createWalkInCustomerAllowsNullEmailAndPassword() throws BadRequestException, NotFoundException {
        var walkIn = userService.createWalkInCustomer(
                "Karol", "Pobockovy", null,
                "Hlavna", "04001", "10", "Kosice", slovakiaId
        );
        assertNotNull(walkIn.id());
        assertEquals(User.Role.CUSTOMER, walkIn.role());
        assertNull(walkIn.email());
        assertNull(walkIn.passwordHash());
        assertNull(walkIn.phone());
    }
}
