package sk.upjs.ics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sk.upjs.ics.devices.Device;
import sk.upjs.ics.orders.Order;
import sk.upjs.ics.parts.Part;
import sk.upjs.ics.users.User;

import java.util.Map;

/**
 * Pri prvom spusteni nad prazdnou DB vlozi 4 demo ucty (pre kazdu rolu),
 * zakladne suciastky, zariadenia a 3 ukazkove zakazky.
 * Testy tuto triedu nevolaju, takze TestContainers ostavaju ciste.
 */
public final class DemoDataSeeder {

    private static final Logger logger = LoggerFactory.getLogger(DemoDataSeeder.class);

    private DemoDataSeeder() {
    }

    public static void seedIfEmpty() {
        var userDao = Factory.INSTANCE.getUserDao();
        if (!userDao.findAll().isEmpty()) {
            return;
        }

        try {
            var userService = Factory.INSTANCE.getUserService();
            var deviceDao = Factory.INSTANCE.getDeviceDao();
            var partDao = Factory.INSTANCE.getPartDao();
            var orderService = Factory.INSTANCE.getOrderService();
            var orderDao = Factory.INSTANCE.getOrderDao();

            Long slovakiaId = userDao.findAllCountries().entrySet().stream()
                    .filter(e -> "Slovakia".equals(e.getValue()))
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElseGet(() -> userDao.findAllCountries().keySet().iterator().next());

            // 4 demo ucty pre vsetky roly (hesla sa zahashuju cez BCrypt v UserService)
            userService.register(new User(
                    null, null, "Tomas", "Admin", User.Role.ADMIN, true,
                    "admin@shic.sk", "+421901000001", "Jesenna", "04001", "5", "Kosice", slovakiaId
            ), "admin123");

            userService.register(new User(
                    null, null, "Lucia", "Agentova", User.Role.CUSTOMER_SERVICE_AGENT, true,
                    "agent@shic.sk", "+421901000002", "Hlavna", "04001", "12", "Kosice", slovakiaId
            ), "agent123");

            var tech = userService.register(new User(
                    null, null, "Tono", "Technik", User.Role.TECHNICIAN, true,
                    "tech@shic.sk", "+421901000003", "Trieda SNP", "04011", "18", "Kosice", slovakiaId
            ), "tech123");

            var customer = userService.register(new User(
                    null, null, "Peter", "Zakaznik", User.Role.CUSTOMER, true,
                    "customer@shic.sk", "+421901000004", "Mlynska", "04001", "8", "Kosice", slovakiaId
            ), "customer123");

            // zakladne suciastky na sklade
            var partTypes = partDao.findAllPartTypes();
            Long displayType = findIdByName(partTypes, "Display");
            Long batteryType = findIdByName(partTypes, "Battery");
            Long storageType = findIdByName(partTypes, "Storage");
            Long ramType = findIdByName(partTypes, "RAM");
            Long coolingType = findIdByName(partTypes, "Cooling");

            var battery = partDao.create(new Part(null, batteryType, 59.90, "ThinkPad 57Wh Battery", "SHIC-BAT-01", "Lenovo", 10));
            var ssd = partDao.create(new Part(null, storageType, 84.50, "NVMe M.2 1TB SSD", "SHIC-SSD-01", "Samsung", 8));
            partDao.create(new Part(null, displayType, 145.00, "OLED Display 6.1\"", "SHIC-DSP-01", "Apple", 4));
            partDao.create(new Part(null, ramType, 49.00, "DDR5 16GB SO-DIMM", "SHIC-RAM-01", "Kingston", 12));
            partDao.create(new Part(null, coolingType, 19.50, "Laptop Cooling Fan", "SHIC-FAN-01", "Noctua", 6));

            // ukazkove zariadenia
            var deviceTypes = deviceDao.findAllDeviceTypes();
            Long laptopType = findIdByName(deviceTypes, "Laptop");
            Long mobileType = findIdByName(deviceTypes, "Mobile");
            Long pcType = findIdByName(deviceTypes, "PC");

            var laptop = deviceDao.create(new Device(null, laptopType, "Lenovo", "ThinkPad T14", "LNV-T14-9001"));
            var phone = deviceDao.create(new Device(null, mobileType, "Apple", "iPhone 14", "APL-IP14-4412"));
            var desktop = deviceDao.create(new Device(null, pcType, "ASUS", "ROG Strix G15", "ASU-ROG-7720"));

            // 3 ukazkove zakazky v roznych stavoch
            var order1 = orderService.createOrder(
                    laptop.id(), customer.id(), Order.TypeOfService.HARDWARE,
                    "Bateria sa rychlo vybija a notebook je pomaly."
            );
            orderService.assignTechnician(order1.id(), tech.id());
            orderService.updateStatus(order1.id(), Order.OrderStatus.IN_PROGRESS);
            orderService.updateOrderParts(order1.id(), Map.of(battery.id(), 1, ssd.id(), 1));
            orderService.setPriceWithLabor(order1.id(), 35.0);
            orderDao.writeTechnicianNotes(order1.id(), "Vymenena bateria, prebieha klonovanie disku na nove SSD.");

            var order2 = orderService.createOrder(
                    phone.id(), customer.id(), Order.TypeOfService.HARDWARE,
                    "Prasknuty displej po pade, dotyk reaguje len na polovici obrazovky."
            );

            var order3 = orderService.createOrder(
                    desktop.id(), customer.id(), Order.TypeOfService.SOFTWARE,
                    "Operacny system pada do modrej obrazovky pri zatazi."
            );
            orderService.assignTechnician(order3.id(), tech.id());
            orderService.updateStatus(order3.id(), Order.OrderStatus.REPAIRED);
            orderService.setPriceWithLabor(order3.id(), 40.0);
            orderDao.writeTechnicianNotes(order3.id(), "Preinstalovane ovladace GPU a aktualizovany BIOS.");

            logger.info("Demo data seeded. Sample tracking codes: {}, {}, {}",
                    order1.trackingCode(), order2.trackingCode(), order3.trackingCode());
        } catch (Exception e) {
            logger.error("Failed to seed demo data", e);
        }
    }

    private static Long findIdByName(Map<Long, String> lookup, String expectedName) {
        return lookup.entrySet().stream()
                .filter(e -> expectedName.equalsIgnoreCase(e.getValue()))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseGet(() -> lookup.keySet().iterator().next());
    }
}
