package sk.upjs.ics.users;

import org.junit.jupiter.api.Test;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.TestFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Spolocne testy pre MemoryUserDao aj PostgresUserDao.
 */
public abstract class UserDaoTest {

    protected UserDao userDao;

    protected static User user(String email, String firstName, String lastName, User.Role role, Long countryId) {
        return new User(
                null,
                firstName,
                lastName,
                role,
                true,
                email,
                "+421900111222",
                "Jesenna",
                "04001",
                "5",
                "Kosice",
                countryId
        );
    }

    @Test
    void createReadUpdateFindAndDeactivateLifecycle() throws BadRequestException, NotFoundException {
        var unique = TestFactory.uniqueSuffix();

        // overime ciselnik krajin EU a pridanie krajiny mimo EU
        var countries = userDao.findAllCountries();
        assertTrue(countries.size() >= 27, "countries by mali obsahovat aspon 27 krajin EU");
        assertTrue(countries.containsValue("Slovakia"));
        Long slovakiaId = countries.entrySet().stream()
                .filter(e -> "Slovakia".equals(e.getValue()))
                .map(java.util.Map.Entry::getKey)
                .findFirst()
                .orElseThrow();

        Long customCountryId = userDao.createCountry("Switzerland_" + unique);
        assertNotNull(customCountryId);
        assertEquals("Switzerland_" + unique, userDao.findAllCountries().get(customCountryId));
        assertThrows(BadRequestException.class, () -> userDao.createCountry("Switzerland_" + unique));
        assertThrows(BadRequestException.class, () -> userDao.createCountry("switzerland_" + unique));
        assertThrows(BadRequestException.class, () -> userDao.createCountry(" "));

        var email1 = "jano." + unique + "@upjs.sk";
        var email2 = "anna." + unique + "@upjs.sk";

        var created = userDao.create(user(email1, "Jano", "Horvat_" + unique, User.Role.CUSTOMER, slovakiaId));
        assertNotNull(created.id());
        assertNotEquals(0L, created.id());
        assertTrue(created.active());
        assertEquals(created, userDao.findById(created.id()));
        assertEquals(created, userDao.findByEmail(email1));
        assertEquals(created, userDao.findByEmail(email1.toUpperCase()));

        var second = userDao.create(user(email2, "Anna", "Kovac_" + unique, User.Role.TECHNICIAN, customCountryId));
        assertNotEquals(created.id(), second.id());

        // dvaja walk-in zakaznici bez emailu, telefonu a hesla musia prejst
        var walkIn1 = userDao.create(new User(
                null, "Karol", "Walkin1_" + unique, User.Role.CUSTOMER, true,
                null, null, "Hlavna", "04001", "1", "Kosice", slovakiaId
        ));
        var walkIn2 = userDao.create(new User(
                null, "Eva", "Walkin2_" + unique, User.Role.CUSTOMER, true,
                null, null, "Hlavna", "04001", "2", "Kosice", slovakiaId
        ));
        assertNull(walkIn1.email());
        assertNull(userDao.findPasswordHashById(walkIn1.id()));
        assertNull(walkIn1.phone());
        assertEquals(walkIn1, userDao.findById(walkIn1.id()));
        assertEquals(walkIn2, userDao.findById(walkIn2.id()));

        // overime ulozenie a zachovanie password_hash oddelene od entity User (9. prednaska)
        String sampleHash = "$2a$10$testhash123456789012345678901234567890123456789012";
        userDao.updatePasswordHash(created.id(), sampleHash);
        assertEquals(sampleHash, userDao.findPasswordHashById(created.id()));

        // neplatne vstupy, duplicita emailu (aj case-insensitive) a neexistujuce country id
        assertThrows(BadRequestException.class, () -> userDao.create(second.withId(99_999_999L)));
        assertThrows(BadRequestException.class, () -> userDao.create(user(email1, "Dup", "User", User.Role.CUSTOMER, slovakiaId)));
        assertThrows(BadRequestException.class, () -> userDao.create(user(email1.toUpperCase(), "Dup2", "User", User.Role.CUSTOMER, slovakiaId)));
        assertThrows(BadRequestException.class, () -> userDao.create(user("bad." + unique + "@upjs.sk", "Bad", "Country", User.Role.CUSTOMER, 99_999_999L)));
        assertThrows(BadRequestException.class, () -> userDao.create(null));

        assertEquals(1, userDao.findByLastName("Horvat_" + unique).size());
        assertEquals(1, userDao.findByFullName("Anna", "Kovac_" + unique).size());
        assertTrue(userDao.findByRole(User.Role.TECHNICIAN).contains(second));

        // update nesmie prepisat ulozeny password_hash a musi zvladnut aj zmenu volitelnych poli na null
        var renamed = created.withFirstName("Juro").withPhone(null);
        assertEquals(renamed, userDao.update(renamed));
        assertEquals(renamed, userDao.findById(created.id()));
        assertNull(userDao.findById(created.id()).phone());
        assertEquals(sampleHash, userDao.findPasswordHashById(created.id()));

        assertThrows(BadRequestException.class, () -> userDao.update(null));
        assertThrows(BadRequestException.class, () -> userDao.update(renamed.withActive(false)));

        userDao.deactivate(created.id());
        var deactivated = renamed.withActive(false);
        assertEquals(deactivated, userDao.findById(created.id()));
        assertFalse(userDao.findById(created.id()).active());
        assertTrue(userDao.findAll().contains(deactivated));

        assertThrows(BadRequestException.class, () -> userDao.update(deactivated));
        assertThrows(BadRequestException.class, () -> userDao.update(renamed));
        assertThrows(BadRequestException.class, () -> userDao.updatePasswordHash(created.id(), "newHash"));

        assertEquals(deactivated.withActive(true), userDao.reactivate(created.id()));
        assertTrue(userDao.findById(created.id()).active());
        assertEquals(renamed, userDao.update(renamed));

        assertThrows(UnsupportedOperationException.class, () -> userDao.findAll().clear());
        assertThrows(UnsupportedOperationException.class, () -> userDao.findAllCountries().clear());
        assertThrows(NotFoundException.class, () -> userDao.findById(99_999_999L));
        assertThrows(NotFoundException.class, () -> userDao.findByEmail("nikto." + unique + "@upjs.sk"));
        assertThrows(NotFoundException.class, () -> userDao.reactivate(99_999_999L));
    }
}
