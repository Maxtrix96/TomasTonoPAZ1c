package sk.upjs.ics.parts;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.parts.Part;

import java.util.List;

public interface PartDao {

    Part create(Part part) throws NotFoundException;

    Part update(Part part) throws BadRequestException, NotFoundException;

    Part findById(Long id) throws NotFoundException;

    Part findByType(Integer typeOfPart) throws BadRequestException, NotFoundException;

    List<Part> findByName(Long id) throws NotFoundException;

    Part findByProductNumber(String productNumber) throws NotFoundException;

    List<Part> findByBrand(String brand) throws NotFoundException;


    void updateAmountInStock(Long id, Integer amount_in_stock) throws NotFoundException;

    void updatePriceInStock(Long id, Double price) throws NotFoundException;

    List<Part> findAll();

}
