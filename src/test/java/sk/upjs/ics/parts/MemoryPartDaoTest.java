package sk.upjs.ics.parts;

import org.junit.jupiter.api.BeforeEach;

class MemoryPartDaoTest extends PartDaoTest {

    @BeforeEach
    void setUp() {
        this.partDao = new MemoryPartDao();
    }
}
