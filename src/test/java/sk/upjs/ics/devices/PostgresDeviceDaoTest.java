package sk.upjs.ics.devices;

import org.junit.jupiter.api.BeforeEach;
import sk.upjs.ics.TestFactory;

class PostgresDeviceDaoTest extends DeviceDaoTest {

    @BeforeEach
    void setUp() {
        this.deviceDao = new PostgresDeviceDao(TestFactory.INSTANCE.getJdbcOperations());
    }
}
