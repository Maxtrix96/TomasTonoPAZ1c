package sk.upjs.ics.orders;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.Map;

/**
 * Biznis logika pre spravu zakaziek (tracking code, priradenie technika, sklad suciastok, cena).
 */
public interface OrderService {

    /**
     * Vytvori novu zakazku v stave PENDING s dnesnym datumom a unikatnym tracking kodom (SHIC-XXXXXX).
     */
    Order createOrder(
            Long deviceId,
            Long customerId,
            Order.TypeOfService typeOfService,
            String descriptionOfProblem
    ) throws BadRequestException, NotFoundException;

    /**
     * Priradi aktivneho technika (alebo admina - veduci/sef v malej prevadzke) k zakazke.
     * Pri technicianId == null technika odoberie.
     */
    Order assignTechnician(Long orderId, Long technicianId) throws BadRequestException, NotFoundException;

    /**
     * Zmeni stav zakazky a automaticky doplni datum opravy (REPAIRED) alebo dokoncenia + splatnosti (COMPLETED).
     */
    Order updateStatus(Long orderId, Order.OrderStatus newStatus) throws BadRequestException, NotFoundException;

    /**
     * Aktualizuje potrebne suciastky (partId -> mnozstvo) a upravi stav skladu v PartDao o rozdiel kusov.
     */
    Order updateOrderParts(Long orderId, Map<Long, Integer> partQuantities)
            throws BadRequestException, NotFoundException;

    /**
     * Spocita celkovu cenu suciastok priradenych k zakazke.
     */
    double calculatePartsPrice(Long orderId) throws NotFoundException;

    /**
     * Nastavi cenu zakazky ako sumu suciastok + cenu prace technika.
     */
    Order setPriceWithLabor(Long orderId, double laborCost) throws BadRequestException, NotFoundException;
}
