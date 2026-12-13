package sk.upjs.ics.ui;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;
import sk.upjs.ics.BadRequestException;
import sk.upjs.ics.Factory;
import sk.upjs.ics.MainLayoutController;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.ShicApp;
import sk.upjs.ics.UnauthorizedException;
import sk.upjs.ics.users.DefaultUserService;
import sk.upjs.ics.users.User;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;

/**
 * Kontroler obrazovky profilu a nastaveni (osobne udaje vratane emailu, zmena hesla, jazyk a tema).
 */
public class ProfileController {

    @FXML
    private TextField firstNameField;
    @FXML
    private TextField lastNameField;
    @FXML
    private TextField emailField;
    @FXML
    private TextField phoneField;
    @FXML
    private TextField streetField;
    @FXML
    private TextField houseNumberField;
    @FXML
    private TextField cityField;
    @FXML
    private TextField postalCodeField;
    @FXML
    private ComboBox<Long> countryComboBox;
    @FXML
    private Label personalErrorLabel;
    @FXML
    private Label personalSuccessLabel;

    @FXML
    private PasswordField oldPasswordField;
    @FXML
    private TextField visibleOldPasswordField;
    @FXML
    private Button toggleOldPasswordButton;
    @FXML
    private PasswordField newPasswordField;
    @FXML
    private TextField visibleNewPasswordField;
    @FXML
    private Button toggleNewPasswordButton;
    @FXML
    private PasswordField confirmNewPasswordField;
    @FXML
    private TextField visibleConfirmNewPasswordField;
    @FXML
    private Button toggleConfirmNewPasswordButton;
    @FXML
    private Label passwordErrorLabel;
    @FXML
    private Label passwordSuccessLabel;

    @FXML
    private ComboBox<String> languageComboBox;
    @FXML
    private ComboBox<SessionContext.Theme> themeComboBox;
    @FXML
    private ComboBox<SessionContext.StylePack> stylePackComboBox;

    private Map<Long, String> countries = Map.of();
    private MainLayoutController mainLayoutController;

    private boolean oldPasswordVisible;
    private boolean newPasswordVisible;
    private boolean confirmNewPasswordVisible;

    public void setMainLayoutController(MainLayoutController mainLayoutController) {
        this.mainLayoutController = mainLayoutController;
    }

    /**
     * Zosynchronizuje ComboBox temy, ked pouzivatel klikne na tlacidlo temy v hornej liste.
     */
    public void syncThemeSelection() {
        var currentTheme = SessionContext.INSTANCE.getTheme();
        if (themeComboBox != null && themeComboBox.getValue() != currentTheme) {
            themeComboBox.setValue(currentTheme);
        }
    }

    @FXML
    void initialize() {
        configurePasswordToggles();
        loadCountries();
        populateCurrentUser();
        configureSettingsControls();
    }

    private void configurePasswordToggles() {
        visibleOldPasswordField.textProperty().bindBidirectional(oldPasswordField.textProperty());
        visibleNewPasswordField.textProperty().bindBidirectional(newPasswordField.textProperty());
        visibleConfirmNewPasswordField.textProperty().bindBidirectional(confirmNewPasswordField.textProperty());

        toggleOldPasswordButton.setGraphic(FontIcon.of(FontAwesomeSolid.EYE, 14));
        toggleNewPasswordButton.setGraphic(FontIcon.of(FontAwesomeSolid.EYE, 14));
        toggleConfirmNewPasswordButton.setGraphic(FontIcon.of(FontAwesomeSolid.EYE, 14));
    }

    private void loadCountries() {
        countries = Factory.INSTANCE.getUserDao().findAllCountries();
        countryComboBox.setItems(FXCollections.observableArrayList(countries.keySet()));
        countryComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Long id) {
                return id == null ? "" : countries.getOrDefault(id, "");
            }

            @Override
            public Long fromString(String string) {
                return null;
            }
        });
    }

    private void populateCurrentUser() {
        var user = SessionContext.INSTANCE.getCurrentUser();
        if (user == null) {
            return;
        }
        firstNameField.setText(user.firstName());
        lastNameField.setText(user.lastName());
        emailField.setText(user.email() == null ? "" : user.email());
        phoneField.setText(user.phone() == null ? "" : user.phone());
        streetField.setText(user.street());
        houseNumberField.setText(user.houseNumber());
        cityField.setText(user.city());
        postalCodeField.setText(user.postalCode());
        countryComboBox.setValue(user.country());
    }

    private void configureSettingsControls() {
        var context = SessionContext.INSTANCE;

        languageComboBox.setItems(FXCollections.observableArrayList("sk", "en"));
        languageComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(String code) {
                if ("sk".equals(code)) {
                    return context.text("profile.langSk");
                }
                if ("en".equals(code)) {
                    return context.text("profile.langEn");
                }
                return "";
            }

            @Override
            public String fromString(String string) {
                return null;
            }
        });
        String currentLang = "sk".equalsIgnoreCase(context.getLocale().getLanguage()) ? "sk" : "en";
        languageComboBox.setValue(currentLang);
        languageComboBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !newVal.equals(oldVal)) {
                context.setLocale("sk".equals(newVal) ? Locale.of("sk") : Locale.ENGLISH);
                try {
                    ShicApp.loadMainLayout("profile");
                } catch (IOException e) {
                    throw new RuntimeException("Failed to reload layout after language change", e);
                }
            }
        });

        themeComboBox.setItems(FXCollections.observableArrayList(SessionContext.Theme.values()));
        themeComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(SessionContext.Theme theme) {
                if (theme == null) {
                    return "";
                }
                return theme == SessionContext.Theme.LIGHT
                        ? context.text("profile.themeLight")
                        : context.text("profile.themeDark");
            }

            @Override
            public SessionContext.Theme fromString(String string) {
                return null;
            }
        });
        themeComboBox.setValue(context.getTheme());
        themeComboBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && newVal != oldVal) {
                context.setTheme(newVal);
                context.applyTheme(themeComboBox.getScene());
                if (mainLayoutController != null) {
                    mainLayoutController.refreshHeader();
                }
            }
        });

        stylePackComboBox.setItems(FXCollections.observableArrayList(SessionContext.StylePack.values()));
        stylePackComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(SessionContext.StylePack pack) {
                if (pack == null) {
                    return "";
                }
                return pack == SessionContext.StylePack.CLASSIC
                        ? context.text("profile.styleClassic")
                        : context.text("profile.styleChristmas");
            }

            @Override
            public SessionContext.StylePack fromString(String string) {
                return null;
            }
        });
        stylePackComboBox.setValue(context.getStylePack());
        stylePackComboBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && newVal != oldVal) {
                context.setStylePack(newVal);
                context.applyTheme(stylePackComboBox.getScene());
                if (mainLayoutController != null) {
                    mainLayoutController.refreshHeader();
                }
            }
        });
    }

    @FXML
    void onSavePersonalClicked() {
        hideLabels(personalErrorLabel, personalSuccessLabel);
        var context = SessionContext.INSTANCE;
        var current = context.getCurrentUser();
        if (current == null) {
            return;
        }

        String firstName = firstNameField.getText().trim();
        String lastName = lastNameField.getText().trim();
        String email = DefaultUserService.normalizeEmail(emailField.getText());
        String phone = phoneField.getText().trim();
        String street = streetField.getText().trim();
        String houseNumber = houseNumberField.getText().trim();
        String city = cityField.getText().trim();
        String postalCode = postalCodeField.getText().trim();
        Long countryId = countryComboBox.getValue();

        if (firstName.isEmpty() || lastName.isEmpty() || email == null
                || street.isEmpty() || houseNumber.isEmpty() || city.isEmpty()
                || postalCode.isEmpty() || countryId == null) {
            showLabel(personalErrorLabel, context.text("register.errorRequired"));
            return;
        }
        if (!DefaultUserService.isValidEmail(email)) {
            showLabel(personalErrorLabel, context.text("error.user.invalidEmail"));
            return;
        }

        try {
            User updated = new User(
                    current.id(),
                    firstName,
                    lastName,
                    current.role(),
                    current.active(),
                    email,
                    phone.isEmpty() ? null : phone,
                    street,
                    postalCode,
                    houseNumber,
                    city,
                    countryId
            );
            User saved = Factory.INSTANCE.getUserDao().update(updated);
            context.setCurrentUser(saved);
            if (mainLayoutController != null) {
                mainLayoutController.refreshHeader();
            }
            showLabel(personalSuccessLabel, context.text("profile.personalSaved"));
        } catch (BadRequestException | NotFoundException e) {
            showLabel(personalErrorLabel, context.translateError(e));
        }
    }

    @FXML
    void onChangePasswordClicked() {
        hideLabels(passwordErrorLabel, passwordSuccessLabel);
        var context = SessionContext.INSTANCE;
        var current = context.getCurrentUser();
        if (current == null) {
            return;
        }

        String oldPass = oldPasswordField.getText();
        String newPass = newPasswordField.getText();
        String confirmPass = confirmNewPasswordField.getText();

        if (oldPass.isEmpty() || newPass.isEmpty() || confirmPass.isEmpty()) {
            showLabel(passwordErrorLabel, context.text("register.errorRequired"));
            return;
        }
        if (!newPass.equals(confirmPass)) {
            showLabel(passwordErrorLabel, context.text("register.errorPasswordMismatch"));
            return;
        }

        try {
            User updated = Factory.INSTANCE.getUserService().changePassword(current.id(), oldPass, newPass);
            context.setCurrentUser(updated);
            oldPasswordField.clear();
            newPasswordField.clear();
            confirmNewPasswordField.clear();
            showLabel(passwordSuccessLabel, context.text("profile.passwordSaved"));
        } catch (BadRequestException | NotFoundException | UnauthorizedException e) {
            showLabel(passwordErrorLabel, context.translateError(e));
        }
    }

    @FXML
    void onToggleOldPasswordClicked() {
        oldPasswordVisible = !oldPasswordVisible;
        toggleVisibility(oldPasswordField, visibleOldPasswordField, toggleOldPasswordButton, oldPasswordVisible);
    }

    @FXML
    void onToggleNewPasswordClicked() {
        newPasswordVisible = !newPasswordVisible;
        toggleVisibility(newPasswordField, visibleNewPasswordField, toggleNewPasswordButton, newPasswordVisible);
    }

    @FXML
    void onToggleConfirmNewPasswordClicked() {
        confirmNewPasswordVisible = !confirmNewPasswordVisible;
        toggleVisibility(confirmNewPasswordField, visibleConfirmNewPasswordField, toggleConfirmNewPasswordButton, confirmNewPasswordVisible);
    }

    private static void toggleVisibility(PasswordField hidden, TextField visible, Button toggleBtn, boolean show) {
        hidden.setVisible(!show);
        hidden.setManaged(!show);
        visible.setVisible(show);
        visible.setManaged(show);
        toggleBtn.setGraphic(FontIcon.of(show ? FontAwesomeSolid.EYE_SLASH : FontAwesomeSolid.EYE, 14));
    }

    private static void hideLabels(Label... labels) {
        for (var label : labels) {
            label.setVisible(false);
            label.setManaged(false);
        }
    }

    private static void showLabel(Label label, String text) {
        label.setText(text);
        label.setVisible(true);
        label.setManaged(true);
    }
}
