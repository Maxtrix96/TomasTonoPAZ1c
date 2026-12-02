package sk.upjs.ics.parts;

public record Part(
        Long id, // BIGINT NOT NULL PK
        Integer typeOfPart,     // INTEGER NOT NULL toto bude ciselnik
        Double price, // DECIMAL(10,2)
        String partName,   // TODO(Treba toto?), HEJ - tono
        String part_product_number, // TEXT NOT NULL
//        String part_serial_number, // TODO(Treba toto?), NIE - tono
        String partBrand, // TEXT NOT NULL
        Integer amount_in_stock // INTEGER NOT NULL
) {
    public Part(Long id, Integer typeOfPart, Double price, String partName, String part_product_number, String partBrand, Integer amount_in_stock) {
        this.id = id;
        this.typeOfPart = typeOfPart;
        this.price = price;
        this.partName = partName;
        this.part_product_number = part_product_number;
        this.partBrand = partBrand;
        this.amount_in_stock = amount_in_stock;
    }
}
