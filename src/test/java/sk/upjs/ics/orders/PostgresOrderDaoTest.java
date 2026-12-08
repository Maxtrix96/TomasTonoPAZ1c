package sk.upjs.ics.orders;

import org.junit.jupiter.api.BeforeEach;
import sk.upjs.ics.TestFactory;
import sk.upjs.ics.devices.PostgresDeviceDao;
import sk.upjs.ics.parts.PostgresPartDao;
import sk.upjs.ics.users.PostgresUserDao;

class PostgresOrderDaoTest extends OrderDaoTest {

    @BeforeEach
    void setUp() {
        var jdbc = TestFactory.INSTANCE.getJdbcOperations();
        this.userDao = new PostgresUserDao(jdbc);
        this.deviceDao = new PostgresDeviceDao(jdbc);
        this.partDao = new PostgresPartDao(jdbc);
        this.orderDao = new PostgresOrderDao(jdbc);
    }
}
