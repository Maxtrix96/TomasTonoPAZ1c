package sk.upjs.ics.orders;

import lombok.With;
import sk.upjs.ics.parts.Part;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Servisna zakazka pre konkretne zariadenie a zakaznika.
 * technicianId, price a volitelne datumy mozu byt null.
 * partsNeeded drzi mapu potrebnych suciastok a ich poctu (tabulka parts_needed).
 */
@With
public record Order(
        Long id,
        Long deviceId,
        Long customerId,
        Long technicianId,
        Map<Part, Integer> partsNeeded,
        Double price,
        OrderStatus orderStatus,
        LocalDate dateOfCreation,
        LocalDate dateOfRepair,
        LocalDate dateOfCompletion,
        LocalDate paymentDueDate,
        String technicianNotes,
        String descriptionOfProblem,
        TypeOfService typeOfService,
        String trackingCode
) {
    public Order {
        // vzdy pracujeme s vlastnou LinkedHashMap, aby partsNeeded nebolo null
        partsNeeded = partsNeeded == null ? new LinkedHashMap<>() : new LinkedHashMap<>(partsNeeded);
    }

    public enum OrderStatus {
        PENDING,
        DIAGNOSTICS,
        IN_PROGRESS,
        WAITING_FOR_PARTS,
        REPAIRED,
        COMPLETED,
        CANCELLED
    }

    public enum TypeOfService {
        HARDWARE,
        SOFTWARE,
        HARDWARE_AND_SOFTWARE
    }

    /**
     * Nacitanie zakladnych stlpcov zakazky z ResultSetu (bez parts_needed).
     * Suciastky sa doplnaju v ResultSetExtractor v PostgresOrderDao.
     */
    public static Order fromResultSet(ResultSet rs, String prefix) throws SQLException {
        long id = rs.getLong(prefix + "id");
        if (rs.wasNull()) {
            return null;
        }
        long techIdVal = rs.getLong(prefix + "technician_id");
        Long technicianId = rs.wasNull() ? null : techIdVal;

        BigDecimal priceDecimal = rs.getBigDecimal(prefix + "price");
        Double price = priceDecimal == null ? null : priceDecimal.doubleValue();

        return new Order(
                id,
                rs.getLong(prefix + "device_id"),
                rs.getLong(prefix + "customer_id"),
                technicianId,
                new LinkedHashMap<>(),
                price,
                OrderStatus.valueOf(rs.getString(prefix + "order_status")),
                toLocalDate(rs.getDate(prefix + "date_of_creation")),
                toLocalDate(rs.getDate(prefix + "date_of_repair")),
                toLocalDate(rs.getDate(prefix + "date_of_completion")),
                toLocalDate(rs.getDate(prefix + "payment_due_date")),
                rs.getString(prefix + "technician_notes"),
                rs.getString(prefix + "description_of_problem"),
                TypeOfService.valueOf(rs.getString(prefix + "type_of_service")),
                rs.getString(prefix + "tracking_code")
        );
    }

    private static LocalDate toLocalDate(Date date) {
        return date == null ? null : date.toLocalDate();
    }
}
