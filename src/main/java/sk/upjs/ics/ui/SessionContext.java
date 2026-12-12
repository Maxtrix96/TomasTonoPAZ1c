package sk.upjs.ics.ui;

import javafx.scene.Scene;
import sk.upjs.ics.orders.Order;
import sk.upjs.ics.users.User;

import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;

/**
 * Drzi aktualny stav UI sedenia: prihlaseneho pouzivatela, aktivny jazyk (SK/EN) a temu (LIGHT/DARK).
 */
public enum SessionContext {
    INSTANCE;

    public enum Theme {
        LIGHT("/sk/upjs/ics/light.css"),
        DARK("/sk/upjs/ics/dark.css");

        private final String stylesheetPath;

        Theme(String stylesheetPath) {
            this.stylesheetPath = stylesheetPath;
        }

        public String getStylesheetPath() {
            return stylesheetPath;
        }
    }

    public enum StylePack {
        CLASSIC,
        CHRISTMAS
    }

    private static final String BUNDLE_BASE_NAME = "sk.upjs.ics.messages";
    private static final String CHRISTMAS_CSS_PATH = "/sk/upjs/ics/christmas.css";

    private User currentUser;
    private Locale locale;
    private ResourceBundle bundle;
    private Theme theme = Theme.LIGHT;
    private StylePack stylePack = StylePack.CLASSIC;
    private String lastTrackedCode;

    SessionContext() {
        // automaticky vyber jazyka podla systemu, s fallbackom na anglictinu
        Locale systemLocale = Locale.getDefault();
        if ("sk".equalsIgnoreCase(systemLocale.getLanguage())) {
            setLocale(Locale.of("sk"));
        } else {
            setLocale(Locale.ENGLISH);
        }
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public void setCurrentUser(User currentUser) {
        this.currentUser = currentUser;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public void logout() {
        this.currentUser = null;
    }

    public String getLastTrackedCode() {
        return lastTrackedCode;
    }

    public void setLastTrackedCode(String lastTrackedCode) {
        this.lastTrackedCode = lastTrackedCode;
    }

    public boolean canManageAllLookups() {
        return currentUser != null && currentUser.role() == User.Role.ADMIN;
    }

    public boolean canManageTechnicalLookups() {
        return currentUser != null
                && (currentUser.role() == User.Role.ADMIN || currentUser.role() == User.Role.TECHNICIAN);
    }

    public Locale getLocale() {
        return locale;
    }

    public void setLocale(Locale locale) {
        this.locale = Objects.requireNonNull(locale);
        // vzdy nacitame cerstvy bundle pre zvoleny jazyk
        this.bundle = ResourceBundle.getBundle(BUNDLE_BASE_NAME, this.locale);
    }

    public void toggleLanguage() {
        if ("sk".equalsIgnoreCase(locale.getLanguage())) {
            setLocale(Locale.ENGLISH);
        } else {
            setLocale(Locale.of("sk"));
        }
    }

    public ResourceBundle getBundle() {
        return bundle;
    }

    public String text(String key) {
        return bundle.containsKey(key) ? bundle.getString(key) : key;
    }

    public String translateStatus(Order.OrderStatus status) {
        return status == null ? "" : text("status." + status.name());
    }

    public String translateServiceType(Order.TypeOfService type) {
        return type == null ? "" : text("service." + type.name());
    }

    public String translateRole(User.Role role) {
        return role == null ? "" : text("role." + role.name());
    }

    /**
     * Prelozi najcastejsie anglicke chybove spravy zo servisov a DAO do aktualneho jazyka UI.
     * Pre nezname vynimky vrati povodnu spravu ako zalohu.
     */
    public String translateError(Exception e) {
        String msg = (e == null || e.getMessage() == null) ? "" : e.getMessage();
        String lower = msg.toLowerCase(Locale.ROOT);

        if (lower.contains("without an assigned technician")) {
            return text("error.order.noTechnician");
        }
        if (lower.contains("cannot unassign technician")) {
            return text("error.order.cannotUnassign");
        }
        if (lower.contains("inactive technician")) {
            return text("error.order.inactiveTechnician");
        }
        if (lower.contains("not enough stock")) {
            return text("error.order.notEnoughStock");
        }
        if (lower.contains("inactive customer")) {
            return text("error.order.inactiveCustomer");
        }
        if (lower.contains("valid email is required")) {
            return text("error.user.invalidEmail");
        }
        if (lower.contains("password must have at least")) {
            return text("error.user.passwordTooShort");
        }
        if (lower.contains("current password is incorrect")) {
            return text("error.user.wrongOldPassword");
        }
        if (lower.contains("account is inactive")) {
            return text("error.user.inactiveAccount");
        }
        boolean isDuplicate = lower.contains("already exists") || lower.contains("duplicate key");
        if (isDuplicate) {
            if (lower.contains("email")) {
                return text("error.user.duplicateEmail");
            }
            if (lower.contains("part_product_number") || lower.contains("product number")) {
                return text("error.part.duplicateProductNumber");
            }
            if (lower.contains("device_types") || lower.contains("device type")) {
                return text("error.lookup.duplicateDeviceType");
            }
            if (lower.contains("part_types") || lower.contains("part type")) {
                return text("error.lookup.duplicatePartType");
            }
            if (lower.contains("countries") || lower.contains("country")) {
                return text("error.lookup.duplicateCountry");
            }
        }
        return msg.isBlank() ? text("error.generic") : msg;
    }

    public Theme getTheme() {
        return theme;
    }

    public void setTheme(Theme theme) {
        this.theme = Objects.requireNonNull(theme);
    }

    public void toggleTheme() {
        this.theme = (this.theme == Theme.LIGHT) ? Theme.DARK : Theme.LIGHT;
    }

    public StylePack getStylePack() {
        return stylePack;
    }

    public void setStylePack(StylePack stylePack) {
        this.stylePack = Objects.requireNonNull(stylePack);
    }

    /**
     * Aplikuje aktualny CSS subor (light.css alebo dark.css) a volitelne vianocny overlay na danu scenu.
     */
    public void applyTheme(Scene scene) {
        if (scene == null) {
            return;
        }
        var baseUrl = Objects.requireNonNull(
                getClass().getResource(theme.getStylesheetPath()),
                "Missing stylesheet: " + theme.getStylesheetPath()
        );
        if (stylePack == StylePack.CHRISTMAS) {
            var christmasUrl = Objects.requireNonNull(
                    getClass().getResource(CHRISTMAS_CSS_PATH),
                    "Missing stylesheet: " + CHRISTMAS_CSS_PATH
            );
            scene.getStylesheets().setAll(baseUrl.toExternalForm(), christmasUrl.toExternalForm());
        } else {
            scene.getStylesheets().setAll(baseUrl.toExternalForm());
        }
    }
}
