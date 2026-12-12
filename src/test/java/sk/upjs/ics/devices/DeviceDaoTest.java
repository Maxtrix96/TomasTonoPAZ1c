package sk.upjs.ics.devices;

import org.junit.jupiter.api.Test;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.TestFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Spolocne testy pre MemoryDeviceDao aj PostgresDeviceDao.
 */
public abstract class DeviceDaoTest {

    protected DeviceDao deviceDao;

    @Test
    void createUpdateAndQueriesCoverLifecycle() throws BadRequestException, NotFoundException {
        var unique = TestFactory.uniqueSuffix();

        // nacitame existujuci ciselnik a skusime pridat novu kategoriu
        var types = deviceDao.findAllDeviceTypes();
        assertFalse(types.isEmpty(), "device_types by nemali byt prazdne");
        Long existingTypeId = types.keySet().iterator().next();

        Long customTypeId = deviceDao.createDeviceType("Smartwatch_" + unique);
        assertNotNull(customTypeId);
        assertEquals("Smartwatch_" + unique, deviceDao.findAllDeviceTypes().get(customTypeId));
        assertThrows(BadRequestException.class, () -> deviceDao.createDeviceType("Smartwatch_" + unique));
        assertThrows(BadRequestException.class, () -> deviceDao.createDeviceType("smartwatch_" + unique));
        assertThrows(BadRequestException.class, () -> deviceDao.createDeviceType("   "));

        var created = deviceDao.create(new Device(
                null,
                existingTypeId,
                "Lenovo_" + unique,
                "ThinkPad_T14_" + unique,
                "SN-" + unique
        ));
        assertNotNull(created.id());
        assertNotEquals(0L, created.id());
        assertEquals(created, deviceDao.findById(created.id()));

        var second = deviceDao.create(new Device(
                null,
                customTypeId,
                "Garmin_" + unique,
                "Fenix_" + unique,
                "SN2-" + unique
        ));
        assertNotEquals(created.id(), second.id());

        assertThrows(BadRequestException.class, () -> deviceDao.create(null));
        assertThrows(BadRequestException.class, () -> deviceDao.create(created));
        assertThrows(BadRequestException.class, () -> deviceDao.create(
                new Device(null, null, "Brand", "Model", "SN")));
        // neexistujuce id v ciselniku musi zlyhat
        assertThrows(BadRequestException.class, () -> deviceDao.create(
                new Device(null, 99_999_999L, "Brand", "Model", "SN")));

        assertTrue(deviceDao.findByTypeOfDevice(existingTypeId).contains(created));
        assertTrue(deviceDao.findByTypeOfDevice(customTypeId).contains(second));
        assertTrue(deviceDao.findByBrandName("Lenovo_" + unique).contains(created));
        assertTrue(deviceDao.findByModelName("ThinkPad_T14_" + unique).contains(created));
        assertTrue(deviceDao.findByProductNumber("SN-" + unique).contains(created));

        var updated = created.withModel("ThinkPad_X1_" + unique).withTypeOfDevice(customTypeId);
        assertEquals(updated, deviceDao.update(updated));
        assertEquals(updated, deviceDao.findById(created.id()));

        assertTrue(deviceDao.findAll().contains(updated));
        assertThrows(UnsupportedOperationException.class, () -> deviceDao.findAll().clear());
        assertThrows(UnsupportedOperationException.class, () -> deviceDao.findAllDeviceTypes().clear());
        assertThrows(NotFoundException.class, () -> deviceDao.findById(99_999_999L));
        assertThrows(NotFoundException.class, () -> deviceDao.update(updated.withId(99_999_999L)));
        assertThrows(BadRequestException.class, () -> deviceDao.update(updated.withId(null)));
    }
}
