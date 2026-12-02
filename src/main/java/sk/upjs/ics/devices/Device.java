package sk.upjs.ics.devices;

public record Device(
        Long id, // BIGINT NOT NULL PK
        Integer typeOfDevice, // INTEGER NOT NULL - ciselnik
        String brand, // TEXT NOT NULL
        String model, // TEXT NOT NULL
        String product_number // TEXT NOT NULL
) {

    public Device(Long id, Integer typeOfDevice, String brand, String model, String product_number) {
        this.id = id;
        this.typeOfDevice = typeOfDevice;
        this.brand = brand;
        this.model = model;
        this.product_number = product_number;
    }
}
