package sk.upjs.ics.users;

import org.junit.jupiter.api.Test;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.TestFactory;

import static org.junit.jupiter.api.Assertions.*;

public abstract class UserDaoTest {

    protected UserDao userDao;

    protected static User user(String email, String firstName, String lastName, User.Role role) {
        return new User(
                null,
                "$2a$10$testhash123456789012345678901234567890123456789012",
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
                "SK"
        );
    }

    @Test
    void createReadUpdateFindAndDeactivateLifecycle() throws BadRequestException, NotFoundException {
        var unique = TestFactory.uniqueSuffix();
        var email1 = "jano." + unique + "@upjs.sk";
        var email2 = "anna." + unique + "@upjs.sk";

        var created = userDao.create(user(email1, "Jano", "Horvat_" + unique, User.Role.CUSTOMER));
        assertNotNull(created.id());
        assertNotEquals(0L, created.id());
        assertTrue(created.active());
        assertEquals(created, userDao.findById(created.id()));
        assertEquals(created, userDao.findByEmail(email1));
        assertEquals(created, userDao.findByEmail(email1.toUpperCase()));

        var second = userDao.create(user(email2, "Anna", "Kovac_" + unique, User.Role.TECHNICIAN));
        assertNotEquals(created.id(), second.id());

        assertThrows(BadRequestException.class, () -> userDao.create(second.withId(99_999_999L)));
        assertThrows(BadRequestException.class, () -> userDao.create(user(email1, "Dup", "User", User.Role.CUSTOMER)));
        assertThrows(BadRequestException.class, () -> userDao.create(null));

        assertEquals(ListSize.ONE, userDao.findByLastName("Horvat_" + unique).size() == 1 ? ListSize.ONE : ListSize.OTHER);
        assertEquals(ListSize.ONE, userDao.findByFullName("Anna", "Kovac_" + unique).size() == 1 ? ListSize.ONE : ListSize.OTHER);
        assertTrue(userDao.findByRole(User.Role.TECHNICIAN).contains(second));

        var renamed = created.withFirstName("Juro");
        assertEquals(renamed, userDao.update(renamed));
        assertEquals(renamed, userDao.findById(created.id()));

        assertThrows(BadRequestException.class, () -> userDao.update(null));
        assertThrows(BadRequestException.class, () -> userDao.update(renamed.withActive(false)));

        userDao.deactivate(created.id());
        var deactivated = renamed.withActive(false);
        assertEquals(deactivated, userDao.findById(created.id()));
        assertFalse(userDao.findById(created.id()).active());
        assertTrue(userDao.findAll().contains(deactivated));

        assertThrows(BadRequestException.class, () -> userDao.update(deactivated));
        assertThrows(BadRequestException.class, () -> userDao.update(renamed));

        assertEquals(deactivated.withActive(true), userDao.reactivate(created.id()));
        assertTrue(userDao.findById(created.id()).active());
        assertEquals(renamed, userDao.update(renamed));

        assertThrows(UnsupportedOperationException.class, () -> userDao.findAll().clear());
        assertThrows(NotFoundException.class, () -> userDao.findById(99_999_999L));
        assertThrows(NotFoundException.class, () -> userDao.findByEmail("nikto." + unique + "@upjs.sk"));
        assertThrows(NotFoundException.class, () -> userDao.reactivate(99_999_999L));
    }

    private enum ListSize { ONE, OTHER }
}
