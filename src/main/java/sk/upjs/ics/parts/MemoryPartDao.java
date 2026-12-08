package sk.upjs.ics.parts;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

public class MemoryPartDao implements PartDao {

    private final Map<Long, Part> parts = new LinkedHashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);

    @Override
    public Part create(Part part) throws BadRequestException {
        validateForCreate(part);
        boolean productExists = parts.values().stream()
                .anyMatch(p -> p.partProductNumber().equalsIgnoreCase(part.partProductNumber()));
        if (productExists) {
            throw new BadRequestException("Part with product number " + part.partProductNumber() + " already exists");
        }
        long id = nextId.getAndIncrement();
        var created = part.withId(id);
        parts.put(id, created);
        return created;
    }

    @Override
    public Part update(Part part) throws BadRequestException, NotFoundException {
        if (part == null) {
            throw new BadRequestException("Updated part cannot be null");
        }
        if (part.id() == null || part.id().equals(0L)) {
            throw new BadRequestException("Updated part must have an id");
        }
        findById(part.id());
        validateRequiredFields(part);
        boolean productTaken = parts.values().stream()
                .anyMatch(p -> !p.id().equals(part.id())
                        && p.partProductNumber().equalsIgnoreCase(part.partProductNumber()));
        if (productTaken) {
            throw new BadRequestException("Part with product number " + part.partProductNumber() + " already exists");
        }
        parts.put(part.id(), part);
        return part;
    }

    @Override
    public Part findById(Long id) throws NotFoundException {
        if (id == null || !parts.containsKey(id)) {
            throw new NotFoundException("Part with id " + id + " not found");
        }
        return parts.get(id);
    }

    @Override
    public List<Part> findByType(Part.PartType typeOfPart) {
        if (typeOfPart == null) {
            return List.of();
        }
        return parts.values().stream()
                .filter(p -> p.typeOfPart() == typeOfPart)
                .toList();
    }

    @Override
    public List<Part> findByName(String name) {
        if (name == null) {
            return List.of();
        }
        var lower = name.toLowerCase();
        return parts.values().stream()
                .filter(p -> p.partName().toLowerCase().contains(lower))
                .toList();
    }

    @Override
    public Part findByProductNumber(String productNumber) throws NotFoundException {
        if (productNumber == null) {
            throw new NotFoundException("Part with product number null not found");
        }
        return parts.values().stream()
                .filter(p -> p.partProductNumber().equalsIgnoreCase(productNumber))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Part with product number " + productNumber + " not found"));
    }

    @Override
    public List<Part> findByBrand(String brand) {
        if (brand == null) {
            return List.of();
        }
        return parts.values().stream()
                .filter(p -> p.partBrand().equalsIgnoreCase(brand))
                .toList();
    }

    @Override
    public void updateAmountInStock(Long id, Integer amountInStock) throws BadRequestException, NotFoundException {
        if (amountInStock == null || amountInStock < 0) {
            throw new BadRequestException("Amount in stock must be non-negative");
        }
        var existing = findById(id);
        parts.put(id, existing.withAmountInStock(amountInStock));
    }

    @Override
    public void updatePriceInStock(Long id, Double price) throws BadRequestException, NotFoundException {
        if (price != null && price < 0) {
            throw new BadRequestException("Price must be non-negative");
        }
        var existing = findById(id);
        parts.put(id, existing.withPrice(price));
    }

    @Override
    public List<Part> findAll() {
        return Collections.unmodifiableList(parts.values().stream().toList());
    }

    static void validateForCreate(Part part) throws BadRequestException {
        if (part == null) {
            throw new BadRequestException("Part cannot be null");
        }
        if (part.id() != null && !part.id().equals(0L)) {
            throw new BadRequestException("Created part cannot have id");
        }
        validateRequiredFields(part);
    }

    static void validateRequiredFields(Part part) throws BadRequestException {
        if (part.typeOfPart() == null
                || isBlank(part.partName())
                || isBlank(part.partProductNumber())
                || isBlank(part.partBrand())
                || part.amountInStock() == null
                || part.amountInStock() < 0
                || (part.price() != null && part.price() < 0)) {
            throw new BadRequestException("Part is missing required fields or has invalid numeric values");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
