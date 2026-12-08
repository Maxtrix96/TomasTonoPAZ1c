package sk.upjs.ics.devices;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.List;

public interface DeviceDao {

    Device create(Device device) throws BadRequestException;

    Device update(Device device) throws BadRequestException, NotFoundException;

    Device findById(Long id) throws NotFoundException;

    List<Device> findByTypeOfDevice(Device.DeviceType typeOfDevice);

    List<Device> findByBrandName(String brandName);

    List<Device> findByModelName(String modelName);

    List<Device> findByProductNumber(String productNumber);

    List<Device> findAll();
}
