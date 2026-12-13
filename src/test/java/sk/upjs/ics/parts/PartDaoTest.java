package sk.upjs.ics.parts;

import org.junit.jupiter.api.Test;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.TestFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Spolocne testy pre MemoryPartDao aj PostgresPartDao.
 */
public abstract class PartDaoTest {

    protected PartDao partDao;

    @Test
    void createUpdateStockPriceAndQueriesCoverLifecycle() throws BadRequestException, NotFoundException {
        var unique = TestFactory.uniqueSuffix();

        // nacitame ciselnik part_types a pridame novu kategoriu
        var types = partDao.findAllPartTypes();
        assertFalse(types.isEmpty(), "part_types by nemali byt prazdne");
        Long existingTypeId = types.keySet().iterator().next();

        Long customTypeId = partDao.createPartType("Speaker_" + unique);
        assertNotNull(customTypeId);
        assertEquals("Speaker_" + unique, partDao.findAllPartTypes().get(customTypeId));
        assertThrows(BadRequestException.class, () -> partDao.createPartType("Speaker_" + unique));
        assertThrows(BadRequestException.class, () -> partDao.createPartType("speaker_" + unique));
        assertThrows(BadRequestException.class, () -> partDao.createPartType(" "));

        var created = partDao.create(new Part(
                null,
                existingTypeId,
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

        // price aj partName mozu byt null
        var nullableFields = partDao.create(new Part(
                null,
                customTypeId,
                null,
                null,
                "PN-NULL-" + unique,
                "Arctic_" + unique,
                25
        ));
        assertNull(nullableFields.price());
        assertNull(nullableFields.partName());
        assertEquals(nullableFields, partDao.findById(nullableFields.id()));

        assertThrows(BadRequestException.class, () -> partDao.create(null));
        assertThrows(BadRequestException.class, () -> partDao.create(created));
        assertThrows(BadRequestException.class, () -> partDao.create(
                new Part(null, existingTypeId, 50.0, "Dup", "PN-DISP-" + unique, "Kingston", 5)));
        assertThrows(BadRequestException.class, () -> partDao.create(
                new Part(null, existingTypeId, 50.0, "DupCase", "pn-disp-" + unique, "Kingston", 5)));
        assertThrows(BadRequestException.class, () -> partDao.create(
                new Part(null, existingTypeId, 50.0, "Neg", "PN-NEG-" + unique, "Kingston", -1)));
        assertThrows(BadRequestException.class, () -> partDao.create(
                new Part(null, 99_999_999L, 50.0, "BadType", "PN-BAD-" + unique, "Kingston", 1)));

        assertTrue(partDao.findByType(existingTypeId).contains(created));
        assertTrue(partDao.findByType(customTypeId).contains(nullableFields));
        assertTrue(partDao.findByName("OLED Screen_" + unique).contains(created));
        assertTrue(partDao.findByBrand("Samsung_" + unique).contains(created));

        var updated = created.withPartName("AMOLED Screen_" + unique)
                .withPrice(159.50)
                .withTypeOfPart(customTypeId);
        assertEquals(updated, partDao.update(updated));
        assertEquals(updated, partDao.findById(created.id()));

        partDao.updateAmountInStock(created.id(), 4);
        assertEquals(4, partDao.findById(created.id()).amountInStock());

        partDao.updatePriceInStock(created.id(), 175.00);
        assertEquals(175.00, partDao.findById(created.id()).price());

        // zmena ceny spat na null musi prejst aj v PostgreSQL
        partDao.updatePriceInStock(created.id(), null);
        assertNull(partDao.findById(created.id()).price());

        assertThrows(BadRequestException.class, () -> partDao.updateAmountInStock(created.id(), -2));
        assertThrows(BadRequestException.class, () -> partDao.updatePriceInStock(created.id(), -10.0));
        assertThrows(BadRequestException.class, () -> partDao.updatePriceInStock(created.id(), Double.NaN));
        assertThrows(BadRequestException.class, () -> partDao.updatePriceInStock(created.id(), Double.POSITIVE_INFINITY));
        assertThrows(BadRequestException.class, () -> partDao.updatePriceInStock(created.id(), 100_000_000.00));
        assertThrows(NotFoundException.class, () -> partDao.updateAmountInStock(99_999_999L, 3));
        assertThrows(NotFoundException.class, () -> partDao.findByProductNumber("PN-MISSING-" + unique));
        assertThrows(UnsupportedOperationException.class, () -> partDao.findAll().clear());
        assertThrows(UnsupportedOperationException.class, () -> partDao.findAllPartTypes().clear());
    }
}
