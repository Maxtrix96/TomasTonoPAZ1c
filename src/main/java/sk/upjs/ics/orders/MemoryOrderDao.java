package sk.upjs.ics.orders;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.parts.Part;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory implementacia OrderDao pre rychle testy bez databazy.
 */
public class MemoryOrderDao implements OrderDao {

    // horna hranica pre PostgreSQL DECIMAL(10,2)
    public static final double MAX_PRICE = 99_999_999.99;

    private final Map<Long, Order> orders = new LinkedHashMap<>();
    // AtomicLong je thread-safe pocitadlo na generovanie ID v pamati (namiesto DB auto-incrementu)
    private final AtomicLong nextId = new AtomicLong(1);

    @Override
    public Order create(Order order) throws BadRequestException {
        validateForCreate(order);
        boolean trackingExists = orders.values().stream()
                .anyMatch(o -> o.trackingCode().equalsIgnoreCase(order.trackingCode()));
        if (trackingExists) {
            throw new BadRequestException("Order with tracking code " + order.trackingCode() + " already exists");
        }
        long id = nextId.getAndIncrement();
        var created = order.withId(id);
        orders.put(id, created);
        return created;
    }

    @Override
    public Order update(Order order) throws BadRequestException, NotFoundException {
        if (order == null) {
            throw new BadRequestException("Updated order cannot be null");
        }
        if (order.id() == null || order.id().equals(0L)) {
            throw new BadRequestException("Updated order must have an id");
        }
        findById(order.id());
        validateRequiredFields(order);
        boolean trackingTaken = orders.values().stream()
                .anyMatch(o -> !o.id().equals(order.id())
                        && o.trackingCode().equalsIgnoreCase(order.trackingCode()));
        if (trackingTaken) {
            throw new BadRequestException("Order with tracking code " + order.trackingCode() + " already exists");
        }
        var stored = order.withPartsNeeded(new LinkedHashMap<>(order.partsNeeded()));
        orders.put(order.id(), stored);
        return stored;
    }

    @Override
    public Order findById(Long id) throws NotFoundException {
        if (id == null || !orders.containsKey(id)) {
            throw new NotFoundException("Order with id " + id + " not found");
        }
        return orders.get(id);
    }

    @Override
    public Order findByTrackingCode(String trackingCode) throws NotFoundException {
        if (trackingCode == null) {
            throw new NotFoundException("Order with tracking code null not found");
        }
        return orders.values().stream()
                .filter(o -> o.trackingCode().equalsIgnoreCase(trackingCode))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Order with tracking code " + trackingCode + " not found"));
    }

    @Override
    public List<Order> findByDeviceId(Long deviceId) {
        if (deviceId == null) {
            return List.of();
        }
        return orders.values().stream()
                .filter(o -> deviceId.equals(o.deviceId()))
                .toList();
    }

    @Override
    public List<Order> findByCustomerId(Long customerId) {
        if (customerId == null) {
            return List.of();
        }
        return orders.values().stream()
                .filter(o -> customerId.equals(o.customerId()))
                .toList();
    }

    @Override
    public List<Order> findByTechnicianId(Long technicianId) {
        if (technicianId == null) {
            return List.of();
        }
        return orders.values().stream()
                .filter(o -> technicianId.equals(o.technicianId()))
                .toList();
    }

    @Override
    public List<Order> findUnassigned() {
        return orders.values().stream()
                .filter(o -> o.technicianId() == null)
                .toList();
    }

    @Override
    public List<Order> findByStatus(Order.OrderStatus status) {
        if (status == null) {
            return List.of();
        }
        return orders.values().stream()
                .filter(o -> o.orderStatus() == status)
                .toList();
    }

    @Override
    public void assignTechnician(Long orderId, Long technicianId) throws BadRequestException, NotFoundException {
        var existing = findById(orderId);
        orders.put(orderId, existing.withTechnicianId(technicianId));
    }

    @Override
    public Map<Part, Integer> getPartsNeeded(Long orderId) throws NotFoundException {
        return Collections.unmodifiableMap(findById(orderId).partsNeeded());
    }

    @Override
    public void updatePartsNeeded(Long orderId, Map<Part, Integer> partsNeeded)
            throws BadRequestException, NotFoundException {
        validatePartsNeeded(partsNeeded);
        var existing = findById(orderId);
        orders.put(orderId, existing.withPartsNeeded(
                partsNeeded == null ? new LinkedHashMap<>() : new LinkedHashMap<>(partsNeeded)));
    }

    @Override
    public void setPrice(Long orderId, Double price) throws BadRequestException, NotFoundException {
        if (price != null && (!Double.isFinite(price) || price < 0 || price > MAX_PRICE)) {
            throw new BadRequestException("Price must be between 0 and " + MAX_PRICE);
        }
        var existing = findById(orderId);
        orders.put(orderId, existing.withPrice(price));
    }

    @Override
    public void setOrderStatus(Long orderId, Order.OrderStatus orderStatus)
            throws BadRequestException, NotFoundException {
        if (orderStatus == null) {
            throw new BadRequestException("Order status cannot be null");
        }
        var existing = findById(orderId);
        orders.put(orderId, existing.withOrderStatus(orderStatus));
    }

    @Override
    public void setDateOfRepair(Long orderId, LocalDate dateOfRepair) throws NotFoundException {
        var existing = findById(orderId);
        orders.put(orderId, existing.withDateOfRepair(dateOfRepair));
    }

    @Override
    public void setDateOfCompletion(Long orderId, LocalDate dateOfCompletion) throws NotFoundException {
        var existing = findById(orderId);
        orders.put(orderId, existing.withDateOfCompletion(dateOfCompletion));
    }

    @Override
    public void setPaymentDueDate(Long orderId, LocalDate paymentDueDate) throws NotFoundException {
        var existing = findById(orderId);
        orders.put(orderId, existing.withPaymentDueDate(paymentDueDate));
    }

    @Override
    public void writeTechnicianNotes(Long orderId, String technicianNotes) throws NotFoundException {
        var existing = findById(orderId);
        orders.put(orderId, existing.withTechnicianNotes(technicianNotes));
    }

    @Override
    public void appendTechnicianNotes(Long orderId, String technicianNotes) throws NotFoundException {
        var existing = findById(orderId);
        if (technicianNotes == null || technicianNotes.isBlank()) {
            return;
        }
        var current = existing.technicianNotes();
        var updatedNotes = (current == null || current.isBlank())
                ? technicianNotes
                : current + "\n" + technicianNotes;
        orders.put(orderId, existing.withTechnicianNotes(updatedNotes));
    }

    @Override
    public List<Order> findAll() {
        return Collections.unmodifiableList(orders.values().stream().toList());
    }

    static void validateForCreate(Order order) throws BadRequestException {
        if (order == null) {
            throw new BadRequestException("Order cannot be null");
        }
        if (order.id() != null && !order.id().equals(0L)) {
            throw new BadRequestException("Created order cannot have id");
        }
        validateRequiredFields(order);
    }

    static void validateRequiredFields(Order order) throws BadRequestException {
        if (order.deviceId() == null
                || order.customerId() == null
                || order.orderStatus() == null
                || order.dateOfCreation() == null
                || order.typeOfService() == null
                || order.trackingCode() == null || order.trackingCode().isBlank()
                || (order.price() != null && (!Double.isFinite(order.price()) || order.price() < 0 || order.price() > MAX_PRICE))) {
            throw new BadRequestException("Order is missing required fields or has invalid price");
        }
        validatePartsNeeded(order.partsNeeded());
    }

    static void validatePartsNeeded(Map<Part, Integer> partsNeeded) throws BadRequestException {
        if (partsNeeded == null) {
            return;
        }
        for (var entry : partsNeeded.entrySet()) {
            if (entry.getKey() == null || entry.getKey().id() == null) {
                throw new BadRequestException("Part in partsNeeded must have an id");
            }
            if (entry.getValue() == null || entry.getValue() <= 0) {
                throw new BadRequestException("Part quantity must be positive");
            }
        }
    }
}
