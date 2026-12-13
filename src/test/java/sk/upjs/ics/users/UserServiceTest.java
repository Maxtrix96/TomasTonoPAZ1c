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
                null, "Tomas", "Vavercak", User.Role.CUSTOMER, true,
                "  Tomas@SHIC.sk ", "+421900123456",
                "Jesenna", "04001", "5", "Kosice", slovakiaId
        );

        var registered = userService.register(newUser, "tajneHeslo123");
        assertNotNull(registered.id());
        assertEquals("tomas@shic.sk", registered.email());
        String storedHash = userDao.findPasswordHashById(registered.id());
        assertNotNull(storedHash);
        assertNotEquals("tajneHeslo123", storedHash, "heslo musi byt zahashovane cez BCrypt");

        // uspesne prihlasenie aj s velkymi pismenami v emaili
        var loggedIn = userService.authenticate("TOMAS@SHIC.SK", "tajneHeslo123");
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
    void registerRejectsInvalidEmailOrShortOrBlankPassword() {
        var badEmailUser = new User(
                null, "Jano", "Test", User.Role.CUSTOMER, true,
                "niejeemail", null, "Hlavna", "04001", "1", "Kosice", slovakiaId
        );
        assertThrows(BadRequestException.class, () -> userService.register(badEmailUser, "heslo123"));
        assertThrows(BadRequestException.class, () -> userService.register(badEmailUser.withEmail("@"), "heslo123"));
        assertThrows(BadRequestException.class, () -> userService.register(badEmailUser.withEmail("a b@shic.sk"), "heslo123"));

        var okEmailUser = badEmailUser.withEmail("jano@shic.sk");
        assertThrows(BadRequestException.class, () -> userService.register(okEmailUser, "123"));
        assertThrows(BadRequestException.class, () -> userService.register(okEmailUser, "      "));
        assertThrows(BadRequestException.class, () -> userService.register(okEmailUser, null));
    }

    @Test
    void createWalkInCustomerRequiresPhoneOrEmailAndAllowsNullPassword() throws BadRequestException, NotFoundException {
        // bez telefonu aj bez emailu nesmie prejst
        assertThrows(BadRequestException.class, () -> userService.createWalkInCustomer(
                "Karol", "BezKontaktu", null, null,
                "Hlavna", "04001", "10", "Kosice", slovakiaId
        ));

        // s telefonom a bez emailu
        var walkInByPhone = userService.createWalkInCustomer(
                "Karol", "Pobockovy", "+421905111222",
                "Hlavna", "04001", "10", "Kosice", slovakiaId
        );
        assertNotNull(walkInByPhone.id());
        assertEquals(User.Role.CUSTOMER, walkInByPhone.role());
        assertNull(walkInByPhone.email());
        assertNull(userDao.findPasswordHashById(walkInByPhone.id()));
        assertEquals("+421905111222", walkInByPhone.phone());

        // s emailom a bez telefonu (druhy clovek s rovnakym menom aj bez telefonu)
        var walkInByEmail = userService.createWalkInCustomer(
                "Karol", "Pobockovy", "karol.walkin@shic.sk", null,
                "Mlynska", "04001", "4", "Kosice", slovakiaId
        );
        assertNotNull(walkInByEmail.id());
        assertEquals("karol.walkin@shic.sk", walkInByEmail.email());
        assertNull(walkInByEmail.phone());
        assertNull(userDao.findPasswordHashById(walkInByEmail.id()));
    }
}
