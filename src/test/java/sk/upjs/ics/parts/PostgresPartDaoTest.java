package sk.upjs.ics.parts;

import org.junit.jupiter.api.BeforeEach;
import sk.upjs.ics.TestFactory;

class PostgresPartDaoTest extends PartDaoTest {

    @BeforeEach
    void setUp() {
        this.partDao = new PostgresPartDao(TestFactory.INSTANCE.getJdbcOperations());
    }
}
