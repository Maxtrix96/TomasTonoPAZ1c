package sk.upjs.ics.parts;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.List;

public interface PartDao {

    Part create(Part part) throws BadRequestException;

    Part update(Part part) throws BadRequestException, NotFoundException;

    Part findById(Long id) throws NotFoundException;

    List<Part> findByType(Part.PartType typeOfPart);

    List<Part> findByName(String name);

    Part findByProductNumber(String productNumber) throws NotFoundException;

    List<Part> findByBrand(String brand);

    void updateAmountInStock(Long id, Integer amountInStock) throws BadRequestException, NotFoundException;

    void updatePriceInStock(Long id, Double price) throws BadRequestException, NotFoundException;

    List<Part> findAll();
}
