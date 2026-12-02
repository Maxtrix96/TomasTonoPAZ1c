package sk.upjs.ics.devices;

import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.NotFoundException;

import java.util.List;

public interface DeviceDao {
    Device create(Device device) throws BadRequestException;

    Device update(Device device) throws BadRequestException, NotFoundException;

    Device findById(Long id) throws NotFoundException;

    List<Device> findByTypeOfDevice(Integer typeOfDevice) throws NotFoundException;

    List<Device> findByBrandName(String brandName) throws NotFoundException;

    List<Device> findByModelName(String modelName) throws NotFoundException;

    List<Device> findByProductNumber(String productNumber) throws NotFoundException;

    List<Device> findAll();
}
