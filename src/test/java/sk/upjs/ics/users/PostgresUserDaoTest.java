package sk.upjs.ics.users;

import org.junit.jupiter.api.BeforeEach;
import sk.upjs.ics.TestFactory;

class PostgresUserDaoTest extends UserDaoTest {

    @BeforeEach
    void setUp() {
        this.userDao = new PostgresUserDao(TestFactory.INSTANCE.getJdbcOperations());
    }
}
