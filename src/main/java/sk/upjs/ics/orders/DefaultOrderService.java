package sk.upjs.ics.orders;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.devices.DeviceDao;
import sk.upjs.ics.parts.Part;
import sk.upjs.ics.parts.PartDao;
import sk.upjs.ics.users.User;
import sk.upjs.ics.users.UserDao;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Predvolena implementacia OrderService.
 * Spaja operacie nad OrderDao, PartDao, DeviceDao a UserDao.
 */
public class DefaultOrderService implements OrderService {

    private static final Logger logger = LoggerFactory.getLogger(DefaultOrderService.class);
    private static final String TRACKING_SALT = System.getProperty("TRACKING_SALT", "SHIC-PAZ1C-SALT");
    private static final int TRACKING_HEX_LENGTH = 8;
    private static final int PAYMENT_DUE_DAYS = 14;

    private final OrderDao orderDao;
    private final DeviceDao deviceDao;
    private final UserDao userDao;
    private final PartDao partDao;

    public DefaultOrderService(OrderDao orderDao, DeviceDao deviceDao, UserDao userDao, PartDao partDao) {
        this.orderDao = Objects.requireNonNull(orderDao);
        this.deviceDao = Objects.requireNonNull(deviceDao);
        this.userDao = Objects.requireNonNull(userDao);
        this.partDao = Objects.requireNonNull(partDao);
    }

    @Override
    public Order createOrder(
            Long deviceId,
            Long customerId,
            Order.TypeOfService typeOfService,
            String descriptionOfProblem
    ) throws BadRequestException, NotFoundException {
        if (deviceId == null || customerId == null || typeOfService == null) {
            throw new BadRequestException("Device, customer and service type are required");
        }
        // overime, ze zariadenie aj zakaznik existuju
        deviceDao.findById(deviceId);
        var customer = userDao.findById(customerId);
        if (!customer.active()) {
            throw new BadRequestException("Cannot create order for inactive customer");
        }

        // najprv ulozime objednavku s docasnym unikatnym kodom, aby jej DB pridelila id
        String tempCode = "TMP-" + UUID.randomUUID();
        var order = new Order(
                null,
                deviceId,
                customerId,
                null,
                new LinkedHashMap<>(),
                null,
                Order.OrderStatus.PENDING,
                LocalDate.now(),
                null,
                null,
                null,
                null,
                descriptionOfProblem,
                typeOfService,
                tempCode
        );
        var created = orderDao.create(order);

        // z prideleneho id + customerId + soli vypocitame finalny SHA-256 tracking code
        String trackingCode = generateTrackingCode(created.id(), created.customerId());
        var saved = orderDao.update(created.withTrackingCode(trackingCode));
        logger.info("Created order id={} code={} customerId={}", saved.id(), saved.trackingCode(), customerId);
        return saved;
    }

    @Override
    public Order assignTechnician(Long orderId, Long technicianId) throws BadRequestException, NotFoundException {
        var existing = orderDao.findById(orderId);
        if (technicianId == null) {
            if (existing.orderStatus() != Order.OrderStatus.PENDING
                    && existing.orderStatus() != Order.OrderStatus.CANCELLED) {
                throw new BadRequestException(
                        "Cannot unassign technician while order is in status " + existing.orderStatus()
                );
            }
        } else {
            if (isClosedStatus(existing.orderStatus())) {
                throw new BadRequestException("Cannot modify a closed order (" + existing.orderStatus() + ")");
            }
            var technician = userDao.findById(technicianId);
            if (!technician.active()) {
                throw new BadRequestException("Cannot assign inactive technician");
            }
            // admin (veduci/sef v malej prevadzke) moze zakazku prevziat tiez
            if (technician.role() != User.Role.TECHNICIAN && technician.role() != User.Role.ADMIN) {
                throw new BadRequestException("Assigned user must have role TECHNICIAN or ADMIN");
            }
        }
        orderDao.assignTechnician(orderId, technicianId);
        logger.info("Assigned technicianId={} to order id={}", technicianId, orderId);
        return orderDao.findById(orderId);
    }

    @Override
    public Order updateStatus(Long orderId, Order.OrderStatus newStatus)
            throws BadRequestException, NotFoundException {
        if (newStatus == null) {
            throw new BadRequestException("Order status cannot be null");
        }
        var existing = orderDao.findById(orderId);
        // bez aktivneho priradeneho technika je mozne zostat len v PENDING alebo zakazku zrusit (CANCELLED)
        if (newStatus != Order.OrderStatus.PENDING && newStatus != Order.OrderStatus.CANCELLED) {
            if (existing.technicianId() == null) {
                throw new BadRequestException("Cannot move order to " + newStatus + " without an assigned technician");
            }
            var assignedTech = userDao.findById(existing.technicianId());
            if (!assignedTech.active()) {
                throw new BadRequestException(
                        "Cannot move order to " + newStatus + " while assigned technician is inactive"
                );
            }
        }

        // pri zruseni zakazky vratime vsetky priradene suciastky spat na sklad a vymazeme cenu
        if (newStatus == Order.OrderStatus.CANCELLED) {
            if (!existing.partsNeeded().isEmpty()) {
                applyPartsUpdate(existing, Map.of());
            }
            if (existing.price() != null) {
                orderDao.setPrice(orderId, null);
            }
        }

        orderDao.setOrderStatus(orderId, newStatus);

        LocalDate today = LocalDate.now();
        if (newStatus == Order.OrderStatus.REPAIRED && existing.dateOfRepair() == null) {
            orderDao.setDateOfRepair(orderId, today);
        } else if (newStatus == Order.OrderStatus.COMPLETED) {
            if (existing.dateOfRepair() == null) {
                orderDao.setDateOfRepair(orderId, today);
            }
            if (existing.dateOfCompletion() == null) {
                orderDao.setDateOfCompletion(orderId, today);
            }
            if (existing.paymentDueDate() == null) {
                orderDao.setPaymentDueDate(orderId, today.plusDays(PAYMENT_DUE_DAYS));
            }
        }

        logger.info("Order id={} status changed {} -> {}", orderId, existing.orderStatus(), newStatus);
        return orderDao.findById(orderId);
    }

    @Override
    public Order updateOrderParts(Long orderId, Map<Long, Integer> partQuantities)
            throws BadRequestException, NotFoundException {
        var existingOrder = orderDao.findById(orderId);
        if (isClosedStatus(existingOrder.orderStatus())) {
            throw new BadRequestException("Cannot modify parts for a closed order (" + existingOrder.orderStatus() + ")");
        }
        applyPartsUpdate(existingOrder, partQuantities);
        return orderDao.findById(orderId);
    }

    private void applyPartsUpdate(Order existingOrder, Map<Long, Integer> partQuantities)
            throws BadRequestException, NotFoundException {
        Map<Long, Integer> desired = partQuantities == null ? Map.of() : partQuantities;

        for (var entry : desired.entrySet()) {
            if (entry.getKey() == null) {
                throw new BadRequestException("Part id cannot be null");
            }
            if (entry.getValue() == null || entry.getValue() <= 0) {
                throw new BadRequestException("Part quantity must be positive");
            }
        }

        // povodne pocty suciastok na tejto zakazke
        Map<Long, Integer> previous = new LinkedHashMap<>();
        for (var entry : existingOrder.partsNeeded().entrySet()) {
            previous.put(entry.getKey().id(), entry.getValue());
        }

        var allPartIds = new LinkedHashSet<Long>();
        allPartIds.addAll(previous.keySet());
        allPartIds.addAll(desired.keySet());

        // 1. prechod: nacitame vsetky dotknute suciastky a skontrolujeme zasoby na sklade
        Map<Long, Part> loadedParts = new LinkedHashMap<>();
        for (Long partId : allPartIds) {
            var part = partDao.findById(partId);
            int delta = desired.getOrDefault(partId, 0) - previous.getOrDefault(partId, 0);
            if (delta > 0 && part.amountInStock() < delta) {
                throw new BadRequestException(
                        "Not enough stock for part " + part.partProductNumber()
                                + " (available: " + part.amountInStock() + ", needed extra: " + delta + ")"
                );
            }
            loadedParts.put(partId, part);
        }

        // 2. prechod: upravime sklad o rozdiel a ulozime novu mapu parts_needed
        for (Long partId : allPartIds) {
            int delta = desired.getOrDefault(partId, 0) - previous.getOrDefault(partId, 0);
            if (delta != 0) {
                var part = loadedParts.get(partId);
                int newStock = part.amountInStock() - delta;
                partDao.updateAmountInStock(partId, newStock);
                loadedParts.put(partId, part.withAmountInStock(newStock));
            }
        }

        Map<Part, Integer> updatedPartsNeeded = new LinkedHashMap<>();
        for (var entry : desired.entrySet()) {
            updatedPartsNeeded.put(loadedParts.get(entry.getKey()), entry.getValue());
        }
        orderDao.updatePartsNeeded(existingOrder.id(), updatedPartsNeeded);
        logger.info("Updated parts for order id={} (count={})", existingOrder.id(), updatedPartsNeeded.size());
    }

    @Override
    public double calculatePartsPrice(Long orderId) throws NotFoundException {
        var order = orderDao.findById(orderId);
        double sum = 0.0;
        for (var entry : order.partsNeeded().entrySet()) {
            Double partPrice = entry.getKey().price();
            if (partPrice != null) {
                sum += partPrice * entry.getValue();
            }
        }
        return roundToTwoDecimals(sum);
    }

    @Override
    public Order setPriceWithLabor(Long orderId, double laborCost)
            throws BadRequestException, NotFoundException {
        if (!Double.isFinite(laborCost) || laborCost < 0 || laborCost > MemoryOrderDao.MAX_PRICE) {
            throw new BadRequestException("Price must be between 0 and " + MemoryOrderDao.MAX_PRICE);
        }
        var existing = orderDao.findById(orderId);
        if (isClosedStatus(existing.orderStatus())) {
            throw new BadRequestException("Cannot modify a closed order (" + existing.orderStatus() + ")");
        }
        double total = roundToTwoDecimals(calculatePartsPrice(orderId) + laborCost);
        if (total > MemoryOrderDao.MAX_PRICE) {
            throw new BadRequestException("Price must be between 0 and " + MemoryOrderDao.MAX_PRICE);
        }
        orderDao.setPrice(orderId, total);
        return orderDao.findById(orderId);
    }

    private static boolean isClosedStatus(Order.OrderStatus status) {
        return status == Order.OrderStatus.CANCELLED || status == Order.OrderStatus.COMPLETED;
    }

    private static String generateTrackingCode(Long orderId, Long customerId) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            String payload = orderId + ":" + customerId + ":" + TRACKING_SALT;
            byte[] hash = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
            String hex = HexFormat.of().withUpperCase().formatHex(hash);
            return "SHIC-" + hex.substring(0, TRACKING_HEX_LENGTH);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    private static double roundToTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
