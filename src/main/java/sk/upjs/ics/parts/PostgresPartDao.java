package sk.upjs.ics.parts;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.math.BigDecimal;
import java.sql.Types;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PostgreSQL implementacia PartDao pomocou Spring JdbcOperations.
 */
public class PostgresPartDao implements PartDao {

    private static final String BASE_SELECT = """
            SELECT id, type, price, part_name, part_product_number, part_brand, amount_in_stock
            FROM parts
            """;

    private final JdbcOperations jdbcOperations;
    private final RowMapper<Part> rowMapper = (rs, rowNum) -> Part.fromResultSet(rs, "");

    public PostgresPartDao(JdbcOperations jdbcOperations) {
        this.jdbcOperations = jdbcOperations;
    }

    @Override
    public Part create(Part part) throws BadRequestException {
        MemoryPartDao.validateForCreate(part);
        ensureProductNumberUniqueIgnoreCase(part.partProductNumber(), null);

        var query = """
                INSERT INTO parts
                    (type, price, part_name, part_product_number, part_brand, amount_in_stock)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        var keyHolder = new GeneratedKeyHolder();
        try {
            jdbcOperations.update(conn -> {
                var ps = conn.prepareStatement(query, new String[]{"id"});
                ps.setLong(1, part.typeOfPart());
                if (part.price() == null) {
                    ps.setNull(2, Types.DECIMAL);
                } else {
                    ps.setBigDecimal(2, BigDecimal.valueOf(part.price()));
                }
                if (part.partName() == null) {
                    ps.setNull(3, Types.VARCHAR);
                } else {
                    ps.setString(3, part.partName());
                }
                ps.setString(4, part.partProductNumber());
                ps.setString(5, part.partBrand());
                ps.setInt(6, part.amountInStock());
                return ps;
            }, keyHolder);
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot create part: " + e.getMostSpecificCause().getMessage());
        }

        long newId = keyHolder.getKey().longValue();
        try {
            return findById(newId);
        } catch (NotFoundException e) {
            throw new IllegalStateException("Newly created part not found", e);
        }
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
        MemoryPartDao.validateRequiredFields(part);
        ensureProductNumberUniqueIgnoreCase(part.partProductNumber(), part.id());

        var query = """
                UPDATE parts
                SET type = ?, price = ?, part_name = ?, part_product_number = ?,
                    part_brand = ?, amount_in_stock = ?
                WHERE id = ?
                """;
        try {
            jdbcOperations.update(
                    query,
                    part.typeOfPart(),
                    part.price() == null ? null : BigDecimal.valueOf(part.price()),
                    part.partName(),
                    part.partProductNumber(),
                    part.partBrand(),
                    part.amountInStock(),
                    part.id()
            );
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot update part: " + e.getMostSpecificCause().getMessage());
        }
        return findById(part.id());
    }

    @Override
    public Part findById(Long id) throws NotFoundException {
        if (id == null) {
            throw new NotFoundException("Part with id null not found");
        }
        var query = BASE_SELECT + " WHERE id = ?";
        try {
            return jdbcOperations.queryForObject(query, rowMapper, id);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Part with id %d not found".formatted(id));
        }
    }

    @Override
    public List<Part> findByType(Long typeOfPart) {
        if (typeOfPart == null) {
            return List.of();
        }
        var query = BASE_SELECT + " WHERE type = ? ORDER BY id";
        return Collections.unmodifiableList(jdbcOperations.query(query, rowMapper, typeOfPart));
    }

    @Override
    public List<Part> findByName(String name) {
        if (name == null) {
            return List.of();
        }
        var query = BASE_SELECT + " WHERE part_name IS NOT NULL AND LOWER(part_name) LIKE LOWER(?) ORDER BY id";
        return Collections.unmodifiableList(jdbcOperations.query(query, rowMapper, "%" + name + "%"));
    }

    @Override
    public Part findByProductNumber(String productNumber) throws NotFoundException {
        if (productNumber == null) {
            throw new NotFoundException("Part with product number null not found");
        }
        var query = BASE_SELECT + " WHERE LOWER(part_product_number) = LOWER(?)";
        try {
            return jdbcOperations.queryForObject(query, rowMapper, productNumber);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Part with product number %s not found".formatted(productNumber));
        }
    }

    @Override
    public List<Part> findByBrand(String brand) {
        if (brand == null) {
            return List.of();
        }
        var query = BASE_SELECT + " WHERE LOWER(part_brand) = LOWER(?) ORDER BY id";
        return Collections.unmodifiableList(jdbcOperations.query(query, rowMapper, brand));
    }

    @Override
    public void updateAmountInStock(Long id, Integer amountInStock) throws BadRequestException, NotFoundException {
        if (amountInStock == null || amountInStock < 0) {
            throw new BadRequestException("Amount in stock must be non-negative");
        }
        findById(id);
        jdbcOperations.update("UPDATE parts SET amount_in_stock = ? WHERE id = ?", amountInStock, id);
    }

    @Override
    public void updatePriceInStock(Long id, Double price) throws BadRequestException, NotFoundException {
        if (price != null && (!Double.isFinite(price) || price < 0 || price > MemoryPartDao.MAX_PRICE)) {
            throw new BadRequestException("Price must be between 0 and " + MemoryPartDao.MAX_PRICE);
        }
        findById(id);
        try {
            jdbcOperations.update(
                    "UPDATE parts SET price = ? WHERE id = ?",
                    price == null ? null : BigDecimal.valueOf(price),
                    id
            );
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot update part price: " + e.getMostSpecificCause().getMessage());
        }
    }

    @Override
    public List<Part> findAll() {
        return Collections.unmodifiableList(jdbcOperations.query(BASE_SELECT + " ORDER BY id", rowMapper));
    }

    @Override
    public Map<Long, String> findAllPartTypes() {
        var query = "SELECT id, name FROM part_types ORDER BY id";
        Map<Long, String> result = new LinkedHashMap<>();
        jdbcOperations.query(query, rs -> {
            result.put(rs.getLong("id"), rs.getString("name"));
        });
        return Collections.unmodifiableMap(result);
    }

    @Override
    public Long createPartType(String name) throws BadRequestException {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("Part type name cannot be empty");
        }
        String trimmed = name.trim();
        Integer existingCount = jdbcOperations.queryForObject(
                "SELECT COUNT(*) FROM part_types WHERE LOWER(name) = LOWER(?)",
                Integer.class,
                trimmed
        );
        if (existingCount != null && existingCount > 0) {
            throw new BadRequestException("Part type '" + trimmed + "' already exists");
        }
        var query = "INSERT INTO part_types (name) VALUES (?)";
        var keyHolder = new GeneratedKeyHolder();
        try {
            jdbcOperations.update(conn -> {
                var ps = conn.prepareStatement(query, new String[]{"id"});
                ps.setString(1, trimmed);
                return ps;
            }, keyHolder);
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Cannot create part type: " + e.getMostSpecificCause().getMessage());
        }
        return keyHolder.getKey().longValue();
    }

    private void ensureProductNumberUniqueIgnoreCase(String productNumber, Long excludePartId)
            throws BadRequestException {
        Integer count = excludePartId == null
                ? jdbcOperations.queryForObject(
                "SELECT COUNT(*) FROM parts WHERE LOWER(part_product_number) = LOWER(?)",
                Integer.class, productNumber)
                : jdbcOperations.queryForObject(
                "SELECT COUNT(*) FROM parts WHERE LOWER(part_product_number) = LOWER(?) AND id <> ?",
                Integer.class, productNumber, excludePartId);
        if (count != null && count > 0) {
            throw new BadRequestException("Part with product number " + productNumber + " already exists");
        }
    }
}
