package sk.upjs.ics.ui;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;
import sk.upjs.ics.Factory;
import sk.upjs.ics.UnauthorizedException;
import sk.upjs.ics.users.UserService;

/**
 * Kontroler modalneho prihlasovacieho okna (overuje heslo cez UserService + BCrypt).
 */
public class LoginController {

    private final UserService userService = Factory.INSTANCE.getUserService();
    private boolean authenticated;
    private boolean passwordVisible;

    @FXML
    private TextField emailField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private TextField visiblePasswordField;
    @FXML
    private Button togglePasswordButton;
    @FXML
    private Label errorLabel;

    public boolean isAuthenticated() {
        return authenticated;
    }

    @FXML
    void initialize() {
        // obojsmerne prepojenie (3. prednaska): obe polia zdielaju ten isty text hesla
        visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty());
        updateEyeIcon();
    }

    @FXML
    void onTogglePasswordVisibility() {
        passwordVisible = !passwordVisible;
        visiblePasswordField.setVisible(passwordVisible);
        visiblePasswordField.setManaged(passwordVisible);
        passwordField.setVisible(!passwordVisible);
        passwordField.setManaged(!passwordVisible);
        updateEyeIcon();
    }

    private void updateEyeIcon() {
        var icon = FontIcon.of(passwordVisible ? FontAwesomeSolid.EYE_SLASH : FontAwesomeSolid.EYE, 14);
        togglePasswordButton.setGraphic(icon);
    }

    @FXML
    void onLoginClicked() {
        var context = SessionContext.INSTANCE;
        String email = emailField.getText() == null ? "" : emailField.getText().trim();
        String password = passwordField.getText() == null ? "" : passwordField.getText();

        if (email.isBlank() || password.isBlank()) {
            showError(context.text("login.errorEmpty"));
            return;
        }

        try {
            var user = userService.authenticate(email, password);
            context.setCurrentUser(user);
            this.authenticated = true;
            emailField.getScene().getWindow().hide();
        } catch (UnauthorizedException e) {
            showError(context.text("login.errorInvalid"));
        }
    }

    @FXML
    void onCancelClicked() {
        emailField.getScene().getWindow().hide();
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }
}
