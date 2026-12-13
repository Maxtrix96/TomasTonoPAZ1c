package sk.upjs.ics.orders;

import org.junit.jupiter.api.Test;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.TestFactory;
import sk.upjs.ics.devices.Device;
import sk.upjs.ics.devices.DeviceDao;
import sk.upjs.ics.parts.Part;
import sk.upjs.ics.parts.PartDao;
import sk.upjs.ics.users.User;
import sk.upjs.ics.users.UserDao;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public abstract class OrderDaoTest {

    protected OrderDao orderDao;
    protected UserDao userDao;
    protected DeviceDao deviceDao;
    protected PartDao partDao;

    @Test
    void createUpdatePartsNeededAndMutatorsCoverFullLifecycle() throws BadRequestException, NotFoundException {
        var unique = TestFactory.uniqueSuffix();

        Long countryId = userDao.findAllCountries().keySet().iterator().next();
        var customer = userDao.create(new User(
                null,
                "Peter", "Zakaznik", User.Role.CUSTOMER, true,
                "cust." + unique + "@upjs.sk", null,
                "Hlavna", "04001", "10", "Kosice", countryId
        ));
        var technician = userDao.create(new User(
                null,
                "Tomas", "Technik", User.Role.TECHNICIAN, true,
                "tech." + unique + "@upjs.sk", "+421905123456",
                "Trieda SNP", "04011", "22", "Kosice", countryId
        ));
        Long deviceTypeId = deviceDao.findAllDeviceTypes().keySet().iterator().next();
        var device = deviceDao.create(new Device(
                null, deviceTypeId, "Dell", "XPS 13", "DELL-" + unique
        ));
        Long partTypeId = partDao.findAllPartTypes().keySet().iterator().next();
        var part1 = partDao.create(new Part(
                null, partTypeId, 65.00, "XPS Battery " + unique, "BAT-" + unique, "Dell", 8
        ));
        var part2 = partDao.create(new Part(
                null, partTypeId, 89.00, "NVMe 1TB " + unique, "SSD-" + unique, "Samsung", 5
        ));

        var initialParts = new LinkedHashMap<Part, Integer>();
        initialParts.put(part1, 1);

        var created = orderDao.create(new Order(
                null,
                device.id(),
                customer.id(),
                null,
                initialParts,
                null,
                Order.OrderStatus.PENDING,
                LocalDate.of(2026, 12, 1),
                null,
                null,
                null,
                null,
                "Battery drains in 10 minutes",
                Order.TypeOfService.HARDWARE,
                "SHIC-" + unique
        ));

        assertNotNull(created.id());
        assertNull(created.technicianId());
        assertNull(created.price());
        assertEquals(Map.of(part1, 1), created.partsNeeded());
        assertEquals(created, orderDao.findById(created.id()));
        assertEquals(created, orderDao.findByTrackingCode("SHIC-" + unique));
        assertEquals(created, orderDao.findByTrackingCode(("shic-" + unique)));
        assertTrue(orderDao.findUnassigned().contains(created));

        assertThrows(BadRequestException.class, () -> orderDao.create(null));
        assertThrows(BadRequestException.class, () -> orderDao.create(created));
        assertThrows(BadRequestException.class, () -> orderDao.create(created.withId(null)));

        // priradenie technika cez assignTechnician a kontrola findUnassigned
        orderDao.assignTechnician(created.id(), technician.id());
        assertEquals(technician.id(), orderDao.findById(created.id()).technicianId());
        assertFalse(orderDao.findUnassigned().contains(orderDao.findById(created.id())));

        var assigned = orderDao.findById(created.id())
                .withOrderStatus(Order.OrderStatus.IN_PROGRESS);
        assertEquals(assigned, orderDao.update(assigned));

        var updatedParts = new LinkedHashMap<Part, Integer>();
        updatedParts.put(part1, 2);
        updatedParts.put(part2, 1);
        orderDao.updatePartsNeeded(created.id(), updatedParts);
        assertEquals(updatedParts, orderDao.getPartsNeeded(created.id()));

        orderDao.setPrice(created.id(), 219.00);
        orderDao.setOrderStatus(created.id(), Order.OrderStatus.REPAIRED);
        orderDao.setDateOfRepair(created.id(), LocalDate.of(2026, 12, 5));
        orderDao.setDateOfCompletion(created.id(), LocalDate.of(2026, 12, 6));
        orderDao.setPaymentDueDate(created.id(), LocalDate.of(2026, 12, 20));
        orderDao.writeTechnicianNotes(created.id(), "Replaced battery");
        orderDao.appendTechnicianNotes(created.id(), "Installed new SSD");

        var reloaded = orderDao.findById(created.id());
        assertEquals(219.00, reloaded.price());
        assertEquals(Order.OrderStatus.REPAIRED, reloaded.orderStatus());
        assertEquals(LocalDate.of(2026, 12, 5), reloaded.dateOfRepair());
        assertEquals(LocalDate.of(2026, 12, 6), reloaded.dateOfCompletion());
        assertEquals(LocalDate.of(2026, 12, 20), reloaded.paymentDueDate());
        assertEquals("Replaced battery\nInstalled new SSD", reloaded.technicianNotes());

        assertTrue(orderDao.findByDeviceId(device.id()).contains(reloaded));
        assertTrue(orderDao.findByCustomerId(customer.id()).contains(reloaded));
        assertTrue(orderDao.findByTechnicianId(technician.id()).contains(reloaded));
        assertTrue(orderDao.findByStatus(Order.OrderStatus.REPAIRED).contains(reloaded));
        assertTrue(orderDao.findAll().contains(reloaded));

        // overime aj nulovanie ceny a odpriradenie technika na null (aj v PostgreSQL)
        orderDao.setPrice(created.id(), null);
        assertNull(orderDao.findById(created.id()).price());
        orderDao.assignTechnician(created.id(), null);
        assertNull(orderDao.findById(created.id()).technicianId());

        assertThrows(UnsupportedOperationException.class, () -> orderDao.findAll().clear());
        assertThrows(NotFoundException.class, () -> orderDao.findById(99_999_999L));
        assertThrows(NotFoundException.class, () -> orderDao.findByTrackingCode("SHIC-MISSING-" + unique));
        assertThrows(BadRequestException.class, () -> orderDao.setPrice(created.id(), -5.0));
        assertThrows(BadRequestException.class, () -> orderDao.setPrice(created.id(), Double.NaN));
        assertThrows(BadRequestException.class, () -> orderDao.setPrice(created.id(), 100_000_000.00));
        assertThrows(BadRequestException.class, () -> orderDao.updatePartsNeeded(created.id(), Map.of(part1, 0)));
    }
}
