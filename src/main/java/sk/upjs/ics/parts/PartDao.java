package sk.upjs.ics.parts;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.List;
import java.util.Map;

/**
 * DAO rozhranie pre pracu so suciastkami a ciselnikom part_types.
 */
public interface PartDao {

    Part create(Part part) throws BadRequestException;

    Part update(Part part) throws BadRequestException, NotFoundException;

    Part findById(Long id) throws NotFoundException;

    List<Part> findByType(Long typeOfPart);

    List<Part> findByName(String name);

    Part findByProductNumber(String productNumber) throws NotFoundException;

    List<Part> findByBrand(String brand);

    void updateAmountInStock(Long id, Integer amountInStock) throws BadRequestException, NotFoundException;

    void updatePriceInStock(Long id, Double price) throws BadRequestException, NotFoundException;

    List<Part> findAll();

    /**
     * Vrati mapu vsetkych typov suciastok (id -> nazov) z ciselnika part_types.
     */
    Map<Long, String> findAllPartTypes();

    /**
     * Prida novy typ suciastky do ciselnika part_types a vrati jeho nove id.
     */
    Long createPartType(String name) throws BadRequestException;
}
