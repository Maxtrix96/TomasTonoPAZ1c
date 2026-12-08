package sk.upjs.ics.parts;

import org.junit.jupiter.api.Test;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.TestFactory;

import static org.junit.jupiter.api.Assertions.*;

public abstract class PartDaoTest {

    protected PartDao partDao;

    @Test
    void createUpdateStockPriceAndQueriesCoverLifecycle() throws BadRequestException, NotFoundException {
        var unique = TestFactory.uniqueSuffix();
        var created = partDao.create(new Part(
                null,
                Part.PartType.DISPLAY,
                149.99,
                "OLED Screen_" + unique,
                "PN-DISP-" + unique,
                "Samsung_" + unique,
                10
        ));
        assertNotNull(created.id());
        assertNotEquals(0L, created.id());
        assertEquals(created, partDao.findById(created.id()));
        assertEquals(created, partDao.findByProductNumber("PN-DISP-" + unique));

        var nullablePrice = partDao.create(new Part(
                null,
                Part.PartType.OTHER,
                null,
                "Thermal Paste_" + unique,
                "PN-PASTE-" + unique,
                "Arctic_" + unique,
                25
        ));
        assertNull(nullablePrice.price());
        assertEquals(nullablePrice, partDao.findById(nullablePrice.id()));

        assertThrows(BadRequestException.class, () -> partDao.create(null));
        assertThrows(BadRequestException.class, () -> partDao.create(created));
        assertThrows(BadRequestException.class, () -> partDao.create(
                new Part(null, Part.PartType.RAM, 50.0, "Dup", "PN-DISP-" + unique, "Kingston", 5)));
        assertThrows(BadRequestException.class, () -> partDao.create(
                new Part(null, Part.PartType.RAM, 50.0, "Neg", "PN-NEG-" + unique, "Kingston", -1)));

        assertTrue(partDao.findByType(Part.PartType.DISPLAY).contains(created));
        assertTrue(partDao.findByName("OLED Screen_" + unique).contains(created));
        assertTrue(partDao.findByBrand("Samsung_" + unique).contains(created));

        var updated = created.withPartName("AMOLED Screen_" + unique).withPrice(159.50);
        assertEquals(updated, partDao.update(updated));
        assertEquals(updated, partDao.findById(created.id()));

        partDao.updateAmountInStock(created.id(), 4);
        assertEquals(4, partDao.findById(created.id()).amountInStock());

        partDao.updatePriceInStock(created.id(), 175.00);
        assertEquals(175.00, partDao.findById(created.id()).price());

        assertThrows(BadRequestException.class, () -> partDao.updateAmountInStock(created.id(), -2));
        assertThrows(BadRequestException.class, () -> partDao.updatePriceInStock(created.id(), -10.0));
        assertThrows(NotFoundException.class, () -> partDao.updateAmountInStock(99_999_999L, 3));
        assertThrows(NotFoundException.class, () -> partDao.findByProductNumber("PN-MISSING-" + unique));
        assertThrows(UnsupportedOperationException.class, () -> partDao.findAll().clear());
    }
}
