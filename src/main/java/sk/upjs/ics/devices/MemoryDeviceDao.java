package sk.upjs.ics.devices;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory implementacia DeviceDao (pouziva sa na rychle testy bez databazy).
 */
public class MemoryDeviceDao implements DeviceDao {

    private final Map<Long, Device> devices = new LinkedHashMap<>();
    private final Map<Long, String> deviceTypes = new LinkedHashMap<>();
    // AtomicLong je thread-safe pocitadlo na generovanie ID v pamati (namiesto DB auto-incrementu)
    private final AtomicLong nextId = new AtomicLong(1);
    private final AtomicLong nextTypeId = new AtomicLong(1);

    public MemoryDeviceDao() {
        // rovnake zakladne typy ako v init.sql
        for (String name : List.of("PC", "Laptop", "Mobile", "Tablet", "Console", "Other")) {
            deviceTypes.put(nextTypeId.getAndIncrement(), name);
        }
    }

    @Override
    public Device create(Device device) throws BadRequestException {
        validateForCreate(device);
        if (!deviceTypes.containsKey(device.typeOfDevice())) {
            throw new BadRequestException("Device type with id " + device.typeOfDevice() + " does not exist");
        }
        long id = nextId.getAndIncrement();
        var created = device.withId(id);
        devices.put(id, created);
        return created;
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
        validateRequiredFields(device);
        if (!deviceTypes.containsKey(device.typeOfDevice())) {
            throw new BadRequestException("Device type with id " + device.typeOfDevice() + " does not exist");
        }
        devices.put(device.id(), device);
        return device;
    }

    @Override
    public Device findById(Long id) throws NotFoundException {
        if (id == null || !devices.containsKey(id)) {
            throw new NotFoundException("Device with id " + id + " not found");
        }
        return devices.get(id);
    }

    @Override
    public List<Device> findByTypeOfDevice(Long typeOfDevice) {
        if (typeOfDevice == null) {
            return List.of();
        }
        return devices.values().stream()
                .filter(d -> typeOfDevice.equals(d.typeOfDevice()))
                .toList();
    }

    @Override
    public List<Device> findByBrandName(String brandName) {
        if (brandName == null) {
            return List.of();
        }
        return devices.values().stream()
                .filter(d -> d.brand().equalsIgnoreCase(brandName))
                .toList();
    }

    @Override
    public List<Device> findByModelName(String modelName) {
        if (modelName == null) {
            return List.of();
        }
        return devices.values().stream()
                .filter(d -> d.model().equalsIgnoreCase(modelName))
                .toList();
    }

    @Override
    public List<Device> findByProductNumber(String productNumber) {
        if (productNumber == null) {
            return List.of();
        }
        return devices.values().stream()
                .filter(d -> d.productNumber().equalsIgnoreCase(productNumber))
                .toList();
    }

    @Override
    public List<Device> findAll() {
        return Collections.unmodifiableList(devices.values().stream().toList());
    }

    @Override
    public Map<Long, String> findAllDeviceTypes() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(deviceTypes));
    }

    @Override
    public Long createDeviceType(String name) throws BadRequestException {
        if (isBlank(name)) {
            throw new BadRequestException("Device type name cannot be empty");
        }
        String trimmed = name.trim();
        boolean exists = deviceTypes.values().stream()
                .anyMatch(existing -> existing.equalsIgnoreCase(trimmed));
        if (exists) {
            throw new BadRequestException("Device type '" + trimmed + "' already exists");
        }
        long id = nextTypeId.getAndIncrement();
        deviceTypes.put(id, trimmed);
        return id;
    }

    static void validateForCreate(Device device) throws BadRequestException {
        if (device == null) {
            throw new BadRequestException("Device cannot be null");
        }
        if (device.id() != null && !device.id().equals(0L)) {
            throw new BadRequestException("Created device cannot have id");
        }
        validateRequiredFields(device);
    }

    static void validateRequiredFields(Device device) throws BadRequestException {
        if (device.typeOfDevice() == null
                || isBlank(device.brand())
                || isBlank(device.model())
                || isBlank(device.productNumber())) {
            throw new BadRequestException("Device is missing required fields");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
