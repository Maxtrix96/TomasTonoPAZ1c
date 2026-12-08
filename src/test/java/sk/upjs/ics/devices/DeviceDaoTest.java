package sk.upjs.ics.devices;

import org.junit.jupiter.api.Test;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.TestFactory;

import static org.junit.jupiter.api.Assertions.*;

public abstract class DeviceDaoTest {

    protected DeviceDao deviceDao;

    @Test
    void createUpdateAndQueriesCoverLifecycle() throws BadRequestException, NotFoundException {
        var unique = TestFactory.uniqueSuffix();
        var created = deviceDao.create(new Device(
                null,
                Device.DeviceType.LAPTOP,
                "Lenovo_" + unique,
                "ThinkPad_T14_" + unique,
                "SN-" + unique
        ));
        assertNotNull(created.id());
        assertNotEquals(0L, created.id());
        assertEquals(created, deviceDao.findById(created.id()));

        var second = deviceDao.create(new Device(
                null,
                Device.DeviceType.CONSOLE,
                "Sony_" + unique,
                "PS5_" + unique,
                "SN2-" + unique
        ));
        assertNotEquals(created.id(), second.id());

        assertThrows(BadRequestException.class, () -> deviceDao.create(null));
        assertThrows(BadRequestException.class, () -> deviceDao.create(created));
        assertThrows(BadRequestException.class, () -> deviceDao.create(
                new Device(null, null, "Brand", "Model", "SN")));

        assertTrue(deviceDao.findByTypeOfDevice(Device.DeviceType.LAPTOP).contains(created));
        assertTrue(deviceDao.findByBrandName("Lenovo_" + unique).contains(created));
        assertTrue(deviceDao.findByModelName("ThinkPad_T14_" + unique).contains(created));
        assertTrue(deviceDao.findByProductNumber("SN-" + unique).contains(created));

        var updated = created.withModel("ThinkPad_X1_" + unique);
        assertEquals(updated, deviceDao.update(updated));
        assertEquals(updated, deviceDao.findById(created.id()));

        assertTrue(deviceDao.findAll().contains(updated));
        assertThrows(UnsupportedOperationException.class, () -> deviceDao.findAll().clear());
        assertThrows(NotFoundException.class, () -> deviceDao.findById(99_999_999L));
        assertThrows(NotFoundException.class, () -> deviceDao.update(updated.withId(99_999_999L)));
        assertThrows(BadRequestException.class, () -> deviceDao.update(updated.withId(null)));
    }
}
