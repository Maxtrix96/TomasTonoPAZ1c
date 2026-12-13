package sk.upjs.ics.orders;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.parts.Part;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PostgreSQL implementacia OrderDao pomocou Spring JdbcOperations.
 * Pri nacitani pouziva LEFT JOIN na parts_needed a parts (rovnaky vzor ako MysqlAttendanceDao v attender).
 */
public class PostgresOrderDao implements OrderDao {

    private static final String BASE_SELECT = """
            SELECT
                o.id AS o_id,
                o.device_id AS o_device_id,
                o.customer_id AS o_customer_id,
                o.technician_id AS o_technician_id,
                o.price AS o_price,
                o.order_status AS o_order_status,
                o.date_of_creation AS o_date_of_creation,
                o.date_of_repair AS o_date_of_repair,
                o.date_of_completion AS o_date_of_completion,
                o.payment_due_date AS o_payment_due_date,
                o.technician_notes AS o_technician_notes,
                o.description_of_problem AS o_description_of_problem,
                o.type_of_service AS o_type_of_service,
                o.tracking_code AS o_tracking_code,
                pn.quantity AS pn_quantity,
                p.id AS p_id,
                p.type AS p_type,
                p.price AS p_price,
                p.part_name AS p_part_name,
                p.part_product_number AS p_part_product_number,
                p.part_brand AS p_part_brand,
                p.amount_in_stock AS p_amount_in_stock
            FROM orders o
            LEFT JOIN parts_needed pn ON pn.order_id = o.id
            LEFT JOIN parts p ON p.id = pn.part_id
            """;

    private final JdbcOperations jdbcOperations;

    /**
     * Jedna zakazka moze mat viac suciastok, takze JOIN vrati viac riadkov pre to iste order.id.
     * LinkedHashMap spaja riadky podla order.id a zachovava poradie z ORDER BY.
     */
    private final ResultSetExtractor<List<Order>> resultSetExtractor = rs -> {
        var orderCache = new LinkedHashMap<Long, Order>();
        while (rs.next()) {
            var order = Order.fromResultSet(rs, "o_");
            if (order == null) {
                continue;
            }
            var cachedOrder = orderCache.computeIfAbsent(order.id(), ignored -> order);
            var part = Part.fromResultSet(rs, "p_");
            if (part != null) {
                int quantity = rs.getInt("pn_quantity");
                cachedOrder.partsNeeded().put(part, quantity);
            }
        }
        return orderCache.values().stream().toList();
    };

    public PostgresOrderDao(JdbcOperations jdbcOperations) {
        this.jdbcOperations = jdbcOperations;
    }

    @Override
    public Order create(Order order) throws BadRequestException {
        MemoryOrderDao.validateForCreate(order);

        // ?::enum_order_status a ?::enum_type_of_service pretypuju String z Javy na PostgreSQL ENUM
        var query = """
                INSERT INTO orders (
                    device_id, customer_id, technician_id, price, order_status,
                    date_of_creation, date_of_repair, date_of_completion, payment_due_date,
                    technician_notes, description_of_problem, type_of_service, tracking_code
                ) VALUES (?, ?, ?, ?, ?::enum_order_status, ?, ?, ?, ?, ?, ?, ?::enum_type_of_service, ?)
                """;
        var keyHolder = new GeneratedKeyHolder();
        try {
            jdbcOperations.update(conn -> {
                var ps = conn.prepareStatement(query, new String[]{"id"});
                bindOrderParameters(ps, order);
                return ps;
            }, keyHolder);
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot create order: " + e.getMostSpecificCause().getMessage());
        }

        long newOrderId = keyHolder.getKey().longValue();
        insertPartsNeeded(newOrderId, order.partsNeeded());

        try {
            return findById(newOrderId);
        } catch (NotFoundException e) {
            throw new IllegalStateException("Newly created order not found", e);
        }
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
        MemoryOrderDao.validateRequiredFields(order);

        var query = """
                UPDATE orders
                SET device_id = ?, customer_id = ?, technician_id = ?, price = ?,
                    order_status = ?::enum_order_status, date_of_creation = ?, date_of_repair = ?,
                    date_of_completion = ?, payment_due_date = ?, technician_notes = ?,
                    description_of_problem = ?, type_of_service = ?::enum_type_of_service, tracking_code = ?
                WHERE id = ?
                """;
        try {
            jdbcOperations.update(conn -> {
                var ps = conn.prepareStatement(query);
                bindOrderParameters(ps, order);
                ps.setLong(14, order.id());
                return ps;
            });
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot update order: " + e.getMostSpecificCause().getMessage());
        }

        // prepsanie vazobnej tabulky parts_needed pre danu zakazku
        jdbcOperations.update("DELETE FROM parts_needed WHERE order_id = ?", order.id());
        insertPartsNeeded(order.id(), order.partsNeeded());

        return findById(order.id());
    }

    @Override
    public Order findById(Long id) throws NotFoundException {
        if (id == null) {
            throw new NotFoundException("Order with id null not found");
        }
        var result = jdbcOperations.query(BASE_SELECT + " WHERE o.id = ? ORDER BY p.id", resultSetExtractor, id);
        if (result == null || result.isEmpty()) {
            throw new NotFoundException("Order with id %d not found".formatted(id));
        }
        return result.get(0);
    }

    @Override
    public Order findByTrackingCode(String trackingCode) throws NotFoundException {
        if (trackingCode == null) {
            throw new NotFoundException("Order with tracking code null not found");
        }
        var result = jdbcOperations.query(
                BASE_SELECT + " WHERE LOWER(o.tracking_code) = LOWER(?) ORDER BY p.id",
                resultSetExtractor,
                trackingCode
        );
        if (result == null || result.isEmpty()) {
            throw new NotFoundException("Order with tracking code %s not found".formatted(trackingCode));
        }
        return result.get(0);
    }

    @Override
    public List<Order> findByDeviceId(Long deviceId) {
        if (deviceId == null) {
            return List.of();
        }
        return queryOrderList(" WHERE o.device_id = ? ORDER BY o.id, p.id", deviceId);
    }

    @Override
    public List<Order> findByCustomerId(Long customerId) {
        if (customerId == null) {
            return List.of();
        }
        return queryOrderList(" WHERE o.customer_id = ? ORDER BY o.id, p.id", customerId);
    }

    @Override
    public List<Order> findByTechnicianId(Long technicianId) {
        if (technicianId == null) {
            return List.of();
        }
        return queryOrderList(" WHERE o.technician_id = ? ORDER BY o.id, p.id", technicianId);
    }

    @Override
    public List<Order> findUnassigned() {
        var result = jdbcOperations.query(
                BASE_SELECT + " WHERE o.technician_id IS NULL ORDER BY o.id, p.id",
                resultSetExtractor
        );
        return result == null ? List.of() : Collections.unmodifiableList(result);
    }

    @Override
    public List<Order> findByStatus(Order.OrderStatus status) {
        if (status == null) {
            return List.of();
        }
        return queryOrderList(" WHERE o.order_status = ?::enum_order_status ORDER BY o.id, p.id", status.name());
    }

    @Override
    public void assignTechnician(Long orderId, Long technicianId) throws BadRequestException, NotFoundException {
        findById(orderId);
        try {
            jdbcOperations.update("UPDATE orders SET technician_id = ? WHERE id = ?", technicianId, orderId);
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot assign technician: " + e.getMostSpecificCause().getMessage());
        }
    }

    @Override
    public Map<Part, Integer> getPartsNeeded(Long orderId) throws NotFoundException {
        return Collections.unmodifiableMap(findById(orderId).partsNeeded());
    }

    @Override
    public void updatePartsNeeded(Long orderId, Map<Part, Integer> partsNeeded)
            throws BadRequestException, NotFoundException {
        MemoryOrderDao.validatePartsNeeded(partsNeeded);
        findById(orderId);
        jdbcOperations.update("DELETE FROM parts_needed WHERE order_id = ?", orderId);
        insertPartsNeeded(orderId, partsNeeded);
    }

    @Override
    public void setPrice(Long orderId, Double price) throws BadRequestException, NotFoundException {
        if (price != null && (!Double.isFinite(price) || price < 0 || price > MemoryOrderDao.MAX_PRICE)) {
            throw new BadRequestException("Price must be between 0 and " + MemoryOrderDao.MAX_PRICE);
        }
        findById(orderId);
        try {
            jdbcOperations.update(
                    "UPDATE orders SET price = ? WHERE id = ?",
                    price == null ? null : BigDecimal.valueOf(price),
                    orderId
            );
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot update order price: " + e.getMostSpecificCause().getMessage());
        }
    }

    @Override
    public void setOrderStatus(Long orderId, Order.OrderStatus orderStatus)
            throws BadRequestException, NotFoundException {
        if (orderStatus == null) {
            throw new BadRequestException("Order status cannot be null");
        }
        findById(orderId);
        jdbcOperations.update(
                "UPDATE orders SET order_status = ?::enum_order_status WHERE id = ?",
                orderStatus.name(),
                orderId
        );
    }

    @Override
    public void setDateOfRepair(Long orderId, LocalDate dateOfRepair) throws NotFoundException {
        findById(orderId);
        jdbcOperations.update("UPDATE orders SET date_of_repair = ? WHERE id = ?", toSqlDate(dateOfRepair), orderId);
    }

    @Override
    public void setDateOfCompletion(Long orderId, LocalDate dateOfCompletion) throws NotFoundException {
        findById(orderId);
        jdbcOperations.update(
                "UPDATE orders SET date_of_completion = ? WHERE id = ?",
                toSqlDate(dateOfCompletion),
                orderId
        );
    }

    @Override
    public void setPaymentDueDate(Long orderId, LocalDate paymentDueDate) throws NotFoundException {
        findById(orderId);
        jdbcOperations.update(
                "UPDATE orders SET payment_due_date = ? WHERE id = ?",
                toSqlDate(paymentDueDate),
                orderId
        );
    }

    @Override
    public void writeTechnicianNotes(Long orderId, String technicianNotes) throws NotFoundException {
        findById(orderId);
        jdbcOperations.update("UPDATE orders SET technician_notes = ? WHERE id = ?", technicianNotes, orderId);
    }

    @Override
    public void appendTechnicianNotes(Long orderId, String technicianNotes) throws NotFoundException {
        var existing = findById(orderId);
        if (technicianNotes == null || technicianNotes.isBlank()) {
            return;
        }
        var current = existing.technicianNotes();
        var updated = (current == null || current.isBlank())
                ? technicianNotes
                : current + "\n" + technicianNotes;
        jdbcOperations.update("UPDATE orders SET technician_notes = ? WHERE id = ?", updated, orderId);
    }

    @Override
    public List<Order> findAll() {
        var result = jdbcOperations.query(BASE_SELECT + " ORDER BY o.id, p.id", resultSetExtractor);
        return result == null ? List.of() : Collections.unmodifiableList(result);
    }

    private List<Order> queryOrderList(String whereClause, Object... args) {
        var result = jdbcOperations.query(BASE_SELECT + whereClause, resultSetExtractor, args);
        return result == null ? List.of() : Collections.unmodifiableList(result);
    }

    private void insertPartsNeeded(long orderId, Map<Part, Integer> partsNeeded) throws BadRequestException {
        if (partsNeeded == null || partsNeeded.isEmpty()) {
            return;
        }
        var sql = "INSERT INTO parts_needed (order_id, part_id, quantity) VALUES (?, ?, ?)";
        try {
            for (var entry : partsNeeded.entrySet()) {
                jdbcOperations.update(sql, orderId, entry.getKey().id(), entry.getValue());
            }
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot assign parts to order: " + e.getMostSpecificCause().getMessage());
        }
    }

    private static void bindOrderParameters(PreparedStatement ps, Order order) throws SQLException {
        ps.setLong(1, order.deviceId());
        ps.setLong(2, order.customerId());
        if (order.technicianId() == null) {
            ps.setNull(3, Types.BIGINT);
        } else {
            ps.setLong(3, order.technicianId());
        }
        if (order.price() == null) {
            ps.setNull(4, Types.DECIMAL);
        } else {
            ps.setBigDecimal(4, BigDecimal.valueOf(order.price()));
        }
        ps.setString(5, order.orderStatus().name());
        ps.setDate(6, Date.valueOf(order.dateOfCreation()));
        setNullableDate(ps, 7, order.dateOfRepair());
        setNullableDate(ps, 8, order.dateOfCompletion());
        setNullableDate(ps, 9, order.paymentDueDate());
        if (order.technicianNotes() == null) {
            ps.setNull(10, Types.VARCHAR);
        } else {
            ps.setString(10, order.technicianNotes());
        }
        if (order.descriptionOfProblem() == null) {
            ps.setNull(11, Types.VARCHAR);
        } else {
            ps.setString(11, order.descriptionOfProblem());
        }
        ps.setString(12, order.typeOfService().name());
        ps.setString(13, order.trackingCode());
    }

    private static void setNullableDate(PreparedStatement ps, int idx, LocalDate date) throws SQLException {
        if (date == null) {
            ps.setNull(idx, Types.DATE);
        } else {
            ps.setDate(idx, Date.valueOf(date));
        }
    }

    private static Date toSqlDate(LocalDate date) {
        return date == null ? null : Date.valueOf(date);
    }
}
