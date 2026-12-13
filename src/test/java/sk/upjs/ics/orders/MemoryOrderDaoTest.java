package sk.upjs.ics.orders;

import org.junit.jupiter.api.BeforeEach;
import sk.upjs.ics.devices.MemoryDeviceDao;
import sk.upjs.ics.parts.MemoryPartDao;
import sk.upjs.ics.users.MemoryUserDao;

class MemoryOrderDaoTest extends OrderDaoTest {

    @BeforeEach
    void setUp() {
        this.userDao = new MemoryUserDao();
        this.deviceDao = new MemoryDeviceDao();
        this.partDao = new MemoryPartDao();
        this.orderDao = new MemoryOrderDao();
    }
}
