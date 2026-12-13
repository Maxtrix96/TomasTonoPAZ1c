package sk.upjs.ics.orders;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.devices.Device;
import sk.upjs.ics.devices.DeviceDao;
import sk.upjs.ics.devices.MemoryDeviceDao;
import sk.upjs.ics.parts.MemoryPartDao;
import sk.upjs.ics.parts.Part;
import sk.upjs.ics.parts.PartDao;
import sk.upjs.ics.users.MemoryUserDao;
import sk.upjs.ics.users.User;
import sk.upjs.ics.users.UserDao;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit testy pre biznis logiku v DefaultOrderService (nad Memory*Dao bez Dockera).
 */
class OrderServiceTest {

    private OrderDao orderDao;
    private DeviceDao deviceDao;
    private UserDao userDao;
    private PartDao partDao;
    private OrderService orderService;

    private User customer;
    private User technician;
    private Device device;
    private Part battery;
    private Part ssd;

    @BeforeEach
    void setUp() throws BadRequestException, NotFoundException {
        orderDao = new MemoryOrderDao();
        deviceDao = new MemoryDeviceDao();
        userDao = new MemoryUserDao();
        partDao = new MemoryPartDao();
        orderService = new DefaultOrderService(orderDao, deviceDao, userDao, partDao);

        Long countryId = userDao.findAllCountries().keySet().iterator().next();
        customer = userDao.create(new User(
                null, "Peter", "Zakaznik", User.Role.CUSTOMER, true,
                "peter@shic.sk", null, "Hlavna", "04001", "1", "Kosice", countryId
        ));
        technician = userDao.create(new User(
                null, "Tono", "Technik", User.Role.TECHNICIAN, true,
                "tono@shic.sk", null, "Jesenna", "04001", "5", "Kosice", countryId
        ));
        Long deviceTypeId = deviceDao.findAllDeviceTypes().keySet().iterator().next();
        device = deviceDao.create(new Device(null, deviceTypeId, "Lenovo", "ThinkPad", "SN-100"));

        Long partTypeId = partDao.findAllPartTypes().keySet().iterator().next();
        battery = partDao.create(new Part(null, partTypeId, 50.0, "Bateria", "BAT-1", "Lenovo", 5));
        ssd = partDao.create(new Part(null, partTypeId, 80.5, "NVMe 1TB", "SSD-1", "Samsung", 2));
    }

    @Test
    void createOrderAssignTechnicianAndUpdateStatuses() throws Exception {
        var created = orderService.createOrder(
                device.id(), customer.id(), Order.TypeOfService.HARDWARE, "Nefunguje nabijanie"
        );
        assertNotNull(created.id());
        assertEquals(Order.OrderStatus.PENDING, created.orderStatus());
        assertEquals(LocalDate.now(), created.dateOfCreation());
        assertTrue(created.trackingCode().startsWith("SHIC-"));
        assertEquals(13, created.trackingCode().length());
        assertTrue(created.trackingCode().matches("SHIC-[0-9A-F]{8}"));

        // zakaznik nemoze byt priradeny ako technik
        assertThrows(BadRequestException.class, () -> orderService.assignTechnician(created.id(), customer.id()));

        // bez priradeneho technika sa neda posunut z PENDING na pracovny stav
        assertThrows(BadRequestException.class,
                () -> orderService.updateStatus(created.id(), Order.OrderStatus.DIAGNOSTICS));

        var assigned = orderService.assignTechnician(created.id(), technician.id());
        assertEquals(technician.id(), assigned.technicianId());

        // ak bol priradeny technik deaktivovany, stav nesmie postupit dalej bez nahradneho aktivneho technika
        userDao.deactivate(technician.id());
        assertThrows(BadRequestException.class,
                () -> orderService.updateStatus(created.id(), Order.OrderStatus.IN_PROGRESS));
        userDao.reactivate(technician.id());

        // prechod na REPAIRED nastavi dateOfRepair
        var repaired = orderService.updateStatus(created.id(), Order.OrderStatus.REPAIRED);
        assertEquals(Order.OrderStatus.REPAIRED, repaired.orderStatus());
        assertEquals(LocalDate.now(), repaired.dateOfRepair());
        assertNull(repaired.dateOfCompletion());

        // prechod na COMPLETED nastavi dateOfCompletion aj paymentDueDate (+14 dni)
        var completed = orderService.updateStatus(created.id(), Order.OrderStatus.COMPLETED);
        assertEquals(LocalDate.now(), completed.dateOfCompletion());
        assertEquals(LocalDate.now().plusDays(14), completed.paymentDueDate());

        // uzavretu zakazku (COMPLETED) nie je mozne menit (suciastky, cena, priradenie)
        assertThrows(BadRequestException.class, () -> orderService.updateOrderParts(created.id(), Map.of(battery.id(), 1)));
        assertThrows(BadRequestException.class, () -> orderService.setPriceWithLabor(created.id(), 20.0));
        assertThrows(BadRequestException.class, () -> orderService.assignTechnician(created.id(), technician.id()));
    }

    @Test
    void updateOrderPartsAdjustsStockAndCalculatesPrice() throws Exception {
        var order = orderService.createOrder(
                device.id(), customer.id(), Order.TypeOfService.HARDWARE_AND_SOFTWARE, "Pomale PC + bateria"
        );

        // pridame 2 baterie (sklad 5 -> 3) a 1 SSD (sklad 2 -> 1)
        orderService.updateOrderParts(order.id(), Map.of(battery.id(), 2, ssd.id(), 1));
        assertEquals(3, partDao.findById(battery.id()).amountInStock());
        assertEquals(1, partDao.findById(ssd.id()).amountInStock());
        assertEquals(180.50, orderService.calculatePartsPrice(order.id()));

        // nastavime cenu s pracou +35 EUR -> 215.50 EUR
        var priced = orderService.setPriceWithLabor(order.id(), 35.0);
        assertEquals(215.50, priced.price());
        assertThrows(BadRequestException.class, () -> orderService.setPriceWithLabor(order.id(), -10.0));
        assertThrows(BadRequestException.class, () -> orderService.setPriceWithLabor(order.id(), Double.NaN));
        assertThrows(BadRequestException.class, () -> orderService.setPriceWithLabor(order.id(), Double.POSITIVE_INFINITY));
        assertThrows(BadRequestException.class, () -> orderService.setPriceWithLabor(order.id(), 100_000_000.00));

        // ak znizime baterie z 2 na 1 a odoberieme SSD, kusy sa musia vratit na sklad (4 a 2)
        orderService.updateOrderParts(order.id(), Map.of(battery.id(), 1));
        assertEquals(4, partDao.findById(battery.id()).amountInStock());
        assertEquals(2, partDao.findById(ssd.id()).amountInStock());
        assertEquals(50.0, orderService.calculatePartsPrice(order.id()));

        // ak chceme viac kusov nez je na sklade, vyhodi BadRequestException a sklad sa nezmeni
        assertThrows(BadRequestException.class,
                () -> orderService.updateOrderParts(order.id(), Map.of(battery.id(), 10)));
        assertEquals(4, partDao.findById(battery.id()).amountInStock());

        // pri zruseni zakazky (CANCELLED) sa zostatkove suciastky musia vratit na sklad (4 -> 5) a cena sa vymaze
        var cancelled = orderService.updateStatus(order.id(), Order.OrderStatus.CANCELLED);
        assertEquals(Order.OrderStatus.CANCELLED, cancelled.orderStatus());
        assertTrue(cancelled.partsNeeded().isEmpty());
        assertNull(cancelled.price());
        assertEquals(5, partDao.findById(battery.id()).amountInStock());

        // po zruseni sa nesmu pridat dalsie suciastky ani priradit technik
        assertThrows(BadRequestException.class, () -> orderService.updateOrderParts(order.id(), Map.of(battery.id(), 1)));
        assertThrows(BadRequestException.class, () -> orderService.assignTechnician(order.id(), technician.id()));
    }
}
