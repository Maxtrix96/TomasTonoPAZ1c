package sk.upjs.ics.devices;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.List;
import java.util.Map;

/**
 * DAO rozhranie pre pracu so zariadeniami a ciselnikom device_types.
 */
public interface DeviceDao {

    Device create(Device device) throws BadRequestException;

    Device update(Device device) throws BadRequestException, NotFoundException;

    Device findById(Long id) throws NotFoundException;

    List<Device> findByTypeOfDevice(Long typeOfDevice);

    List<Device> findByBrandName(String brandName);

    List<Device> findByModelName(String modelName);

    List<Device> findByProductNumber(String productNumber);

    List<Device> findAll();

    /**
     * Vrati mapu vsetkych typov zariadeni (id -> nazov) z ciselnika device_types.
     */
    Map<Long, String> findAllDeviceTypes();

    /**
     * Prida novy typ zariadenia do ciselnika device_types a vrati jeho nove id.
     */
    Long createDeviceType(String name) throws BadRequestException;
}
