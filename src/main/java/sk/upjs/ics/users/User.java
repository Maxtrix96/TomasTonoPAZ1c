package sk.upjs.ics.users;

import lombok.With;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Pouzivatel systemu (zakaznik, technik, agent alebo admin).
 * country je id z ciselnikovej tabulky countries.
 * email a phone mozu byt null (napr. walk-in zakaznik vytvoreny na pobocke).
 * Podla 9. prednasky (slajd 25) entita User nedrzi password_hash - hash spravuje iba UserDao/UserService.
 */
@With
public record User(
        Long id,
        String firstName,
        String lastName,
        Role role,
        boolean active,
        String email,
        String phone,
        String street,
        String postalCode,
        String houseNumber,
        String city,
        Long country
) {
    public enum Role {
        CUSTOMER_SERVICE_AGENT,
        TECHNICIAN,
        ADMIN,
        CUSTOMER
    }

    public String fullName() {
        return firstName + " " + lastName;
    }

    /**
     * Nacitanie pouzivatela z riadku ResultSetu (bez password_hash).
     * Prefix sa pouziva pri JOIN dotazoch (inak staci "").
     */
    public static User fromResultSet(ResultSet rs, String prefix) throws SQLException {
        long id = rs.getLong(prefix + "id");
        if (rs.wasNull()) {
            return null;
        }
        return new User(
                id,
                rs.getString(prefix + "first_name"),
                rs.getString(prefix + "last_name"),
                Role.valueOf(rs.getString(prefix + "role")),
                rs.getBoolean(prefix + "active"),
                rs.getString(prefix + "email"),
                rs.getString(prefix + "phone"),
                rs.getString(prefix + "street"),
                rs.getString(prefix + "postal_code"),
                rs.getString(prefix + "house_number"),
                rs.getString(prefix + "city"),
                rs.getLong(prefix + "country")
        );
    }
}
