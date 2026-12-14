package sk.upjs.ics;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;
import sk.upjs.ics.ui.DashboardController;
import sk.upjs.ics.ui.LoginController;
import sk.upjs.ics.ui.ProfileController;
import sk.upjs.ics.ui.RegisterController;
import sk.upjs.ics.ui.SessionContext;
import sk.upjs.ics.ui.TrackingController;
import sk.upjs.ics.ui.UsersController;
import sk.upjs.ics.users.User;

import java.io.IOException;

/**
 * Kontroler hlavneho okna aplikacie: horna navigacna lista + prepinanie obsahu v contentContainer.
 */
public class MainLayoutController {

    @FXML
    private StackPane contentContainer;

    @FXML
    private Label brandLabel;

    @FXML
    private Button trackingNavButton;
    @FXML
    private Button dashboardNavButton;
    @FXML
    private Button newOrderNavButton;
    @FXML
    private Button partsNavButton;
    @FXML
    private Button usersNavButton;
    @FXML
    private Button profileNavButton;

    @FXML
    private Label userBadgeLabel;
    @FXML
    private Button loginNavButton;
    @FXML
    private Button registerNavButton;
    @FXML
    private Button logoutNavButton;
    @FXML
    private Button languageButton;
    @FXML
    private Button themeButton;

    private String activeView = "tracking";
    private ProfileController activeProfileController;

    @FXML
    void initialize() {
        refreshHeader();
    }

    public void showNamedView(String viewName) {
        this.activeView = viewName == null ? "tracking" : viewName;
        this.activeProfileController = null;
        refreshHeader();

        try {
            switch (this.activeView) {
                case "tracking" -> loadTrackingView();
                case "dashboard" -> loadDashboardView();
                case "newOrder" -> loadSimpleView("/sk/upjs/ics/ui/NewOrderView.fxml");
                case "parts" -> loadSimpleView("/sk/upjs/ics/ui/PartsView.fxml");
                case "users" -> loadUsersView();
                case "profile" -> loadProfileView();
                default -> loadTrackingView();
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to load view: " + this.activeView, e);
        }
    }

    private void loadTrackingView() throws IOException {
        var loader = new FXMLLoader(
                getClass().getResource("/sk/upjs/ics/ui/TrackingView.fxml"),
                SessionContext.INSTANCE.getBundle()
        );
        Parent view = loader.load();
        TrackingController controller = loader.getController();
        controller.setMainLayoutController(this);
        contentContainer.getChildren().setAll(view);
    }

    private void loadDashboardView() throws IOException {
        var loader = new FXMLLoader(
                getClass().getResource("/sk/upjs/ics/ui/DashboardView.fxml"),
                SessionContext.INSTANCE.getBundle()
        );
        Parent view = loader.load();
        DashboardController controller = loader.getController();
        controller.setMainLayoutController(this);
        contentContainer.getChildren().setAll(view);
    }

    private void loadUsersView() throws IOException {
        var loader = new FXMLLoader(
                getClass().getResource("/sk/upjs/ics/ui/UsersView.fxml"),
                SessionContext.INSTANCE.getBundle()
        );
        Parent view = loader.load();
        UsersController controller = loader.getController();
        controller.setMainLayoutController(this);
        contentContainer.getChildren().setAll(view);
    }

    private void loadProfileView() throws IOException {
        var loader = new FXMLLoader(
                getClass().getResource("/sk/upjs/ics/ui/ProfileView.fxml"),
                SessionContext.INSTANCE.getBundle()
        );
        Parent view = loader.load();
        ProfileController controller = loader.getController();
        controller.setMainLayoutController(this);
        this.activeProfileController = controller;
        contentContainer.getChildren().setAll(view);
    }

    private void loadSimpleView(String fxmlPath) throws IOException {
        var loader = new FXMLLoader(
                getClass().getResource(fxmlPath),
                SessionContext.INSTANCE.getBundle()
        );
        Parent view = loader.load();
        contentContainer.getChildren().setAll(view);
    }

    /**
     * Aktualizuje hornu listu podla prihlasenej role, aktivneho pohladu a temy.
     */
    public void refreshHeader() {
        var context = SessionContext.INSTANCE;
        var user = context.getCurrentUser();
        boolean loggedIn = user != null;

        setVisibleAndManaged(dashboardNavButton, loggedIn);
        // technik zakazky len opravuje, nevytvara si nove
        setVisibleAndManaged(newOrderNavButton, loggedIn && user.role() != User.Role.TECHNICIAN);
        setVisibleAndManaged(partsNavButton, loggedIn
                && (user.role() == User.Role.ADMIN
                || user.role() == User.Role.TECHNICIAN
                || user.role() == User.Role.CUSTOMER_SERVICE_AGENT));
        // obrazovku Pouzivatelia vidi ADMIN (vsetci) aj AGENT (len zakaznici na upravu udajov)
        setVisibleAndManaged(usersNavButton, loggedIn
                && (user.role() == User.Role.ADMIN || user.role() == User.Role.CUSTOMER_SERVICE_AGENT));
        setVisibleAndManaged(profileNavButton, loggedIn);

        setVisibleAndManaged(userBadgeLabel, loggedIn);
        setVisibleAndManaged(logoutNavButton, loggedIn);
        setVisibleAndManaged(loginNavButton, !loggedIn);
        setVisibleAndManaged(registerNavButton, !loggedIn);

        if (loggedIn) {
            userBadgeLabel.setText(user.fullName() + " (" + context.translateRole(user.role()) + ")");
        }

        if (brandLabel != null) {
            if (context.getStylePack() == SessionContext.StylePack.CHRISTMAS) {
                var snowflake = FontIcon.of(FontAwesomeSolid.SNOWFLAKE, 15, Color.web("#facc15"));
                brandLabel.setGraphic(snowflake);
                brandLabel.setGraphicTextGap(7);
            } else {
                brandLabel.setGraphic(null);
            }
        }

        themeButton.setText(context.getTheme() == SessionContext.Theme.LIGHT
                ? context.text("nav.themeDark")
                : context.text("nav.themeLight"));

        updateActiveNavStyle();
    }

    private void updateActiveNavStyle() {
        clearActive(trackingNavButton, dashboardNavButton, newOrderNavButton,
                partsNavButton, usersNavButton, profileNavButton);
        Button active = switch (activeView) {
            case "dashboard" -> dashboardNavButton;
            case "newOrder" -> newOrderNavButton;
            case "parts" -> partsNavButton;
            case "users" -> usersNavButton;
            case "profile" -> profileNavButton;
            default -> trackingNavButton;
        };
        if (active != null && !active.getStyleClass().contains("nav-button-active")) {
            active.getStyleClass().add("nav-button-active");
        }
    }

    private static void clearActive(Button... buttons) {
        for (var button : buttons) {
            if (button != null) {
                button.getStyleClass().remove("nav-button-active");
            }
        }
    }

    private static void setVisibleAndManaged(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    @FXML
    void onTrackingClicked() {
        showNamedView("tracking");
    }

    @FXML
    void onDashboardClicked() {
        showNamedView("dashboard");
    }

    @FXML
    void onNewOrderClicked() {
        showNamedView("newOrder");
    }

    @FXML
    void onPartsClicked() {
        showNamedView("parts");
    }

    @FXML
    void onUsersClicked() {
        showNamedView("users");
    }

    @FXML
    void onProfileClicked() {
        showNamedView("profile");
    }

    @FXML
    public void onLoginClicked() {
        var context = SessionContext.INSTANCE;
        try {
            var loader = new FXMLLoader(
                    getClass().getResource("/sk/upjs/ics/ui/LoginView.fxml"),
                    context.getBundle()
            );
            Parent pane = loader.load();
            LoginController controller = loader.getController();

            var stage = new Stage();
            stage.initOwner(ShicApp.getPrimaryStage());
            ShicApp.applyAppIcon(stage);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(context.text("login.title"));
            stage.setResizable(false);

            var scene = new Scene(pane, 420, 295);
            context.applyTheme(scene);
            stage.setScene(scene);
            stage.showAndWait();

            if (controller.isAuthenticated()) {
                showNamedView("dashboard");
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to open login window", e);
        }
    }

    @FXML
    public void onRegisterClicked() {
        var context = SessionContext.INSTANCE;
        try {
            var loader = new FXMLLoader(
                    getClass().getResource("/sk/upjs/ics/ui/RegisterView.fxml"),
                    context.getBundle()
            );
            Parent pane = loader.load();
            RegisterController controller = loader.getController();

            var stage = new Stage();
            stage.initOwner(ShicApp.getPrimaryStage());
            ShicApp.applyAppIcon(stage);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(context.text("register.title"));
            stage.setMinWidth(460);
            stage.setMinHeight(560);

            var scene = new Scene(pane, 500, 620);
            context.applyTheme(scene);
            stage.setScene(scene);
            stage.showAndWait();

            if (controller.isRegistered()) {
                showNamedView("dashboard");
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to open registration window", e);
        }
    }

    @FXML
    void onLogoutClicked() {
        SessionContext.INSTANCE.logout();
        showNamedView("tracking");
    }

    @FXML
    void onToggleLanguageClicked() {
        SessionContext.INSTANCE.toggleLanguage();
        try {
            ShicApp.loadMainLayout(activeView);
        } catch (IOException e) {
            throw new RuntimeException("Failed to reload layout for language change", e);
        }
    }

    @FXML
    void onToggleThemeClicked() {
        var context = SessionContext.INSTANCE;
        context.toggleTheme();
        context.applyTheme(contentContainer.getScene());
        if (activeProfileController != null) {
            activeProfileController.syncThemeSelection();
        }
        refreshHeader();
    }
}
