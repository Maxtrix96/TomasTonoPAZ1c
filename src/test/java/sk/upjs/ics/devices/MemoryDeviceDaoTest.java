package sk.upjs.ics.devices;

import org.junit.jupiter.api.BeforeEach;

class MemoryDeviceDaoTest extends DeviceDaoTest {

    @BeforeEach
    void setUp() {
        this.deviceDao = new MemoryDeviceDao();
    }
}
