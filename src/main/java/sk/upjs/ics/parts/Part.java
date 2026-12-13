package sk.upjs.ics.parts;

import lombok.With;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Suciastka na sklade servisu.
 * typeOfPart je id z ciselnikovej tabulky part_types.
 * price a partName mozu byt null.
 */
@With
public record Part(
        Long id,
        Long typeOfPart,
        Double price,
        String partName,
        String partProductNumber,
        String partBrand,
        Integer amountInStock
) {
    /**
     * Nacitanie suciastky z riadku ResultSetu.
     * Prefix sa pouziva pri JOIN dotazoch (napr. "p_" v PostgresOrderDao).
     */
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
                rs.getLong(prefix + "type"),
                price,
                rs.getString(prefix + "part_name"),
                rs.getString(prefix + "part_product_number"),
                rs.getString(prefix + "part_brand"),
                amountInStock
        );
    }
}
