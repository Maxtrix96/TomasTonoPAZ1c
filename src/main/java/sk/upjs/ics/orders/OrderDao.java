package sk.upjs.ics.orders;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.parts.Part;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * DAO rozhranie pre pracu so zakazkami a ich vazbou parts_needed.
 */
public interface OrderDao {

    Order create(Order order) throws BadRequestException;

    Order update(Order order) throws BadRequestException, NotFoundException;

    Order findById(Long id) throws NotFoundException;

    Order findByTrackingCode(String trackingCode) throws NotFoundException;

    List<Order> findByDeviceId(Long deviceId);

    List<Order> findByCustomerId(Long customerId);

    List<Order> findByTechnicianId(Long technicianId);

    /**
     * Vrati zakazky, ktore este nemaju priradeneho technika (technician_id IS NULL).
     */
    List<Order> findUnassigned();

    List<Order> findByStatus(Order.OrderStatus status);

    /**
     * Priradi (alebo odoberie pri null) technika k danej zakazke.
     */
    void assignTechnician(Long orderId, Long technicianId) throws BadRequestException, NotFoundException;

    Map<Part, Integer> getPartsNeeded(Long orderId) throws NotFoundException;

    void updatePartsNeeded(Long orderId, Map<Part, Integer> partsNeeded) throws BadRequestException, NotFoundException;

    void setPrice(Long orderId, Double price) throws BadRequestException, NotFoundException;

    void setOrderStatus(Long orderId, Order.OrderStatus orderStatus) throws BadRequestException, NotFoundException;

    void setDateOfRepair(Long orderId, LocalDate dateOfRepair) throws NotFoundException;

    void setDateOfCompletion(Long orderId, LocalDate dateOfCompletion) throws NotFoundException;

    void setPaymentDueDate(Long orderId, LocalDate paymentDueDate) throws NotFoundException;

    void writeTechnicianNotes(Long orderId, String technicianNotes) throws NotFoundException;

    void appendTechnicianNotes(Long orderId, String technicianNotes) throws NotFoundException;

    List<Order> findAll();
}
