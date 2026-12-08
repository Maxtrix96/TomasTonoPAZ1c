package sk.upjs.ics.devices;

import lombok.With;

import java.sql.ResultSet;
import java.sql.SQLException;

@With
public record Device(
        Long id,
        DeviceType typeOfDevice,
        String brand,
        String model,
        String productNumber
) {
    public enum DeviceType {
        PC,
        LAPTOP,
        MOBILE,
        TABLET,
        CONSOLE,
        OTHER
    }

    public static Device fromResultSet(ResultSet rs, String prefix) throws SQLException {
        long id = rs.getLong(prefix + "id");
        if (rs.wasNull()) {
            return null;
        }
        return new Device(
                id,
                DeviceType.valueOf(rs.getString(prefix + "type")),
                rs.getString(prefix + "brand"),
                rs.getString(prefix + "model"),
                rs.getString(prefix + "product_number")
        );
    }
}
