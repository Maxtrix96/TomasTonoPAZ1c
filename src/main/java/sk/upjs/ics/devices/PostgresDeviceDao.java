package sk.upjs.ics.devices;

import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.Collections;
import java.util.List;

public class PostgresDeviceDao implements DeviceDao {

    private static final String BASE_SELECT = """
            SELECT id, type, brand, model, product_number
            FROM devices
            """;

    private final JdbcOperations jdbcOperations;
    private final RowMapper<Device> rowMapper = (rs, rowNum) -> Device.fromResultSet(rs, "");

    public PostgresDeviceDao(JdbcOperations jdbcOperations) {
        this.jdbcOperations = jdbcOperations;
    }

    @Override
    public Device create(Device device) throws BadRequestException {
        MemoryDeviceDao.validateForCreate(device);

        var query = """
                INSERT INTO devices (type, brand, model, product_number)
                VALUES (?, ?, ?, ?)
                """;
        var keyHolder = new GeneratedKeyHolder();
        jdbcOperations.update(conn -> {
            var ps = conn.prepareStatement(query, new String[]{"id"});
            ps.setString(1, device.typeOfDevice().name());
            ps.setString(2, device.brand());
            ps.setString(3, device.model());
            ps.setString(4, device.productNumber());
            return ps;
        }, keyHolder);

        long newId = keyHolder.getKey().longValue();
        try {
            return findById(newId);
        } catch (NotFoundException e) {
            throw new IllegalStateException("Newly created device not found", e);
        }
    }

    @Override
    public Device update(Device device) throws BadRequestException, NotFoundException {
        if (device == null) {
            throw new BadRequestException("Updated device cannot be null");
        }
        if (device.id() == null || device.id().equals(0L)) {
            throw new BadRequestException("Updated device must have an id");
        }
        findById(device.id());
        MemoryDeviceDao.validateRequiredFields(device);

        var query = """
                UPDATE devices
                SET type = ?, brand = ?, model = ?, product_number = ?
                WHERE id = ?
                """;
        jdbcOperations.update(
                query,
                device.typeOfDevice().name(),
                device.brand(),
                device.model(),
                device.productNumber(),
                device.id()
        );
        return findById(device.id());
    }

    @Override
    public Device findById(Long id) throws NotFoundException {
        if (id == null) {
            throw new NotFoundException("Device with id null not found");
        }
        var query = BASE_SELECT + " WHERE id = ?";
        try {
            return jdbcOperations.queryForObject(query, rowMapper, id);
        } catch (IncorrectResultSizeDataAccessException e) {
            throw new NotFoundException("Device with id %d not found".formatted(id));
        }
    }

    @Override
    public List<Device> findByTypeOfDevice(Device.DeviceType typeOfDevice) {
        if (typeOfDevice == null) {
            return List.of();
        }
        var query = BASE_SELECT + " WHERE type = ? ORDER BY id";
        return Collections.unmodifiableList(jdbcOperations.query(query, rowMapper, typeOfDevice.name()));
    }

    @Override
    public List<Device> findByBrandName(String brandName) {
        if (brandName == null) {
            return List.of();
        }
        var query = BASE_SELECT + " WHERE LOWER(brand) = LOWER(?) ORDER BY id";
        return Collections.unmodifiableList(jdbcOperations.query(query, rowMapper, brandName));
    }

    @Override
    public List<Device> findByModelName(String modelName) {
        if (modelName == null) {
            return List.of();
        }
        var query = BASE_SELECT + " WHERE LOWER(model) = LOWER(?) ORDER BY id";
        return Collections.unmodifiableList(jdbcOperations.query(query, rowMapper, modelName));
    }

    @Override
    public List<Device> findByProductNumber(String productNumber) {
        if (productNumber == null) {
            return List.of();
        }
        var query = BASE_SELECT + " WHERE LOWER(product_number) = LOWER(?) ORDER BY id";
        return Collections.unmodifiableList(jdbcOperations.query(query, rowMapper, productNumber));
    }

    @Override
    public List<Device> findAll() {
        return Collections.unmodifiableList(jdbcOperations.query(BASE_SELECT + " ORDER BY id", rowMapper));
    }
}
