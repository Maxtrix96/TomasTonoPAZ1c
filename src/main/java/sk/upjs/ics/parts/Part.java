package sk.upjs.ics.parts;

import lombok.With;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;

@With
public record Part(
        Long id,
        PartType typeOfPart,
        Double price,
        String partName,
        String partProductNumber,
        String partBrand,
        Integer amountInStock
) {
    public enum PartType {
        DISPLAY,
        BATTERY,
        MOTHERBOARD,
        STORAGE,
        RAM,
        COOLING,
        CONNECTOR,
        OTHER
    }

    public static Part fromResultSet(ResultSet rs, String prefix) throws SQLException {
        long id = rs.getLong(prefix + "id");
        if (rs.wasNull()) {
            return null;
        }
        BigDecimal priceDecimal = rs.getBigDecimal(prefix + "price");
        Double price = priceDecimal == null ? null : priceDecimal.doubleValue();

        int stock = rs.getInt(prefix + "amount_in_stock");
        Integer amountInStock = rs.wasNull() ? 0 : stock;

        return new Part(
                id,
                PartType.valueOf(rs.getString(prefix + "type")),
                price,
                rs.getString(prefix + "part_name"),
                rs.getString(prefix + "part_product_number"),
                rs.getString(prefix + "part_brand"),
                amountInStock
        );
    }
}
