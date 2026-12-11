package sk.upjs.ics.devices;

import lombok.With;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Zariadenie odovzdane do servisu.
 * typeOfDevice je id z ciselnikovej tabulky device_types.
 */
@With
public record Device(
        Long id,
        Long typeOfDevice,
        String brand,
        String model,
        String productNumber
) {
    /**
     * Nacitanie zariadenia z riadku ResultSetu.
     * Prefix sa hodi pri JOIN dotazoch (inak staci "").
     */
    public static Device fromResultSet(ResultSet rs, String prefix) throws SQLException {
        long id = rs.getLong(prefix + "id");
        if (rs.wasNull()) {
            return null;
        }
        return new Device(
                id,
                rs.getLong(prefix + "type"),
                rs.getString(prefix + "brand"),
                rs.getString(prefix + "model"),
                rs.getString(prefix + "product_number")
        );
    }
}
