package sk.upjs.ics.orders;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.parts.Part;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface OrderDao {
    Order create(Order order) throws BadRequestException;

    Order update(Order order) throws BadRequestException, NotFoundException;

    Order findById(Long id) throws NotFoundException;

    List<Order> findByDeviceId(Long deviceId) throws NotFoundException;

    List<Order> findByCustomerId(Long customerId) throws NotFoundException;

    List<Order> findByTechnicianId(Long technicianId) throws NotFoundException;

    Map<Part, Integer> getPartsNeeded(Long orderId) throws NotFoundException;


    void updatePartsNeeded(Long orderId, Map<Part, Integer> partsNeeded) throws NotFoundException;

    void setPrice(Long orderId, Double price) throws NotFoundException;

    void setOrderStatus(Long orderId, Integer orderStatus) throws NotFoundException;

    void setDateOfCompletion(Long orderId, LocalDate dateOfCompletion) throws NotFoundException;

    void setPaymentDueDate(Long orderId, LocalDate paymentDueDate) throws NotFoundException;

    void writeTechnicianNotes(Long orderId, String technicianNotes) throws NotFoundException;

    void appendTechnicianNotes(Long orderId, String technicianNotes) throws NotFoundException;


    List<Order> findAll();
}
