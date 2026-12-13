package sk.upjs.ics.users;

import org.junit.jupiter.api.BeforeEach;

class MemoryUserDaoTest extends UserDaoTest {

    @BeforeEach
    void setUp() {
        this.userDao = new MemoryUserDao();
    }
}
