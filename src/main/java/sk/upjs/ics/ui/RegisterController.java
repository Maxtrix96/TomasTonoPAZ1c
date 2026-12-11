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
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.users.User;
import sk.upjs.ics.users.UserDao;
import sk.upjs.ics.users.UserService;

import java.util.Map;

/**
 * Kontroler modalneho okna na registraciu noveho zakaznika.
 * Zobrazuje krajiny z ciselnika countries (Map<Long, String>) cez StringConverter.
 */
public class RegisterController {

    private final UserDao userDao = Factory.INSTANCE.getUserDao();
    private final UserService userService = Factory.INSTANCE.getUserService();

    private Map<Long, String> countriesMap;
    private boolean registered;
    private boolean passwordVisible;

    @FXML
    private TextField firstNameField;
    @FXML
    private TextField lastNameField;
    @FXML
    private TextField emailField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private TextField visiblePasswordField;
    @FXML
    private PasswordField confirmPasswordField;
    @FXML
    private TextField visibleConfirmPasswordField;
    @FXML
    private Button togglePasswordButton;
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
    private Label errorLabel;

    public boolean isRegistered() {
        return registered;
    }

    @FXML
    void initialize() {
        visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty());
        visibleConfirmPasswordField.textProperty().bindBidirectional(confirmPasswordField.textProperty());
        updateEyeIcon();

        // Variant B: ComboBox drzi Long id krajiny a StringConverter ho preklada na nazov z mapy
        countriesMap = userDao.findAllCountries();
        countryComboBox.setItems(FXCollections.observableArrayList(countriesMap.keySet()));
        countryComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Long id) {
                return id == null ? "" : countriesMap.getOrDefault(id, "");
            }

            @Override
            public Long fromString(String s) {
                return null;
            }
        });

        // predvyberieme Slovensko, ak existuje
        countriesMap.entrySet().stream()
                .filter(e -> "Slovakia".equalsIgnoreCase(e.getValue()))
                .map(Map.Entry::getKey)
                .findFirst()
                .ifPresent(countryComboBox::setValue);
    }

    @FXML
    void onTogglePasswordVisibility() {
        passwordVisible = !passwordVisible;
        visiblePasswordField.setVisible(passwordVisible);
        visiblePasswordField.setManaged(passwordVisible);
        passwordField.setVisible(!passwordVisible);
        passwordField.setManaged(!passwordVisible);

        visibleConfirmPasswordField.setVisible(passwordVisible);
        visibleConfirmPasswordField.setManaged(passwordVisible);
        confirmPasswordField.setVisible(!passwordVisible);
        confirmPasswordField.setManaged(!passwordVisible);
        updateEyeIcon();
    }

    private void updateEyeIcon() {
        var icon = FontIcon.of(passwordVisible ? FontAwesomeSolid.EYE_SLASH : FontAwesomeSolid.EYE, 14);
        togglePasswordButton.setGraphic(icon);
    }

    @FXML
    void onRegisterClicked() {
        var context = SessionContext.INSTANCE;

        String password = passwordField.getText();
        String confirm = confirmPasswordField.getText();
        if (password == null || !password.equals(confirm)) {
            showError(context.text("register.errorPasswordMismatch"));
            return;
        }

        Long countryId = countryComboBox.getValue();
        if (isBlank(firstNameField.getText())
                || isBlank(lastNameField.getText())
                || isBlank(emailField.getText())
                || isBlank(streetField.getText())
                || isBlank(houseNumberField.getText())
                || isBlank(cityField.getText())
                || isBlank(postalCodeField.getText())
                || countryId == null) {
            showError(context.text("register.errorRequired"));
            return;
        }

        var phone = phoneField.getText();
        var newUser = new User(
                null,
                null,
                firstNameField.getText().trim(),
                lastNameField.getText().trim(),
                User.Role.CUSTOMER,
                true,
                emailField.getText().trim(),
                isBlank(phone) ? null : phone.trim(),
                streetField.getText().trim(),
                postalCodeField.getText().trim(),
                houseNumberField.getText().trim(),
                cityField.getText().trim(),
                countryId
        );

        try {
            var created = userService.register(newUser, password);
            context.setCurrentUser(created);
            this.registered = true;
            firstNameField.getScene().getWindow().hide();
        } catch (BadRequestException | NotFoundException e) {
            showError(SessionContext.INSTANCE.translateError(e));
        }
    }

    @FXML
    void onCancelClicked() {
        firstNameField.getScene().getWindow().hide();
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
