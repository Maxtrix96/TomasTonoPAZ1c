package sk.upjs.ics.ui;

import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import sk.upjs.ics.Factory;
import sk.upjs.ics.MainLayoutController;
import sk.upjs.ics.NotFoundException;
import sk.upjs.ics.ShicApp;
import sk.upjs.ics.users.User;

import java.io.IOException;
import java.util.Locale;
import java.util.Objects;

/**
 * Kontroler spravy pouzivatelov:
 * ADMIN vidi vsetkych pouzivatelov (vytvaranie, uprava, aktivacia/deaktivacia),
 * CUSTOMER_SERVICE_AGENT vidi iba zakaznikov a moze im upravit kontaktne udaje a adresu.
 */
public class UsersController {

    @FXML
    private Label subtitleLabel;
    @FXML
    private Button newUserButton;
    @FXML
    private TextField searchField;
    @FXML
    private ComboBox<User.Role> roleFilterComboBox;
    @FXML
    private Button editUserButton;
    @FXML
    private Button toggleActiveButton;
    @FXML
    private Label errorLabel;

    @FXML
    private TableView<User> usersTable;
    @FXML
    private TableColumn<User, Long> idColumn;
    @FXML
    private TableColumn<User, String> nameColumn;
    @FXML
    private TableColumn<User, String> roleColumn;
    @FXML
    private TableColumn<User, String> emailColumn;
    @FXML
    private TableColumn<User, String> phoneColumn;
    @FXML
    private TableColumn<User, String> addressColumn;
    @FXML
    private TableColumn<User, Boolean> statusColumn;

    private final ObservableList<User> masterUsers = FXCollections.observableArrayList();
    private FilteredList<User> filteredUsers;
    private MainLayoutController mainLayoutController;
    private boolean isAdmin;

    public void setMainLayoutController(MainLayoutController mainLayoutController) {
        this.mainLayoutController = mainLayoutController;
    }

    @FXML
    void initialize() {
        var current = SessionContext.INSTANCE.getCurrentUser();
        isAdmin = current != null && current.role() == User.Role.ADMIN;

        if (!isAdmin) {
            subtitleLabel.setText(SessionContext.INSTANCE.text("users.subtitle.agent"));
            setVisibleAndManaged(newUserButton, false);
            setVisibleAndManaged(toggleActiveButton, false);
            setVisibleAndManaged(roleFilterComboBox, false);
        }

        configureRoleFilter();
        configureTable();
        configureFiltering();
        loadUsers();
    }

    private void configureRoleFilter() {
        var context = SessionContext.INSTANCE;
        var roles = FXCollections.<User.Role>observableArrayList();
        roles.add(null); // null = Vsetky roly
        roles.addAll(User.Role.values());
        roleFilterComboBox.setItems(roles);
        roleFilterComboBox.setValue(null);

        roleFilterComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(User.Role role) {
                return role == null ? context.text("users.allRoles") : context.translateRole(role);
            }

            @Override
            public User.Role fromString(String string) {
                return null;
            }
        });
    }

    private void configureTable() {
        var context = SessionContext.INSTANCE;
        usersTable.setPlaceholder(new Label(context.text("users.empty")));

        idColumn.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().id()));
        idColumn.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Long id, boolean empty) {
                super.updateItem(id, empty);
                setText(empty || id == null ? null : "#" + id);
            }
        });
        nameColumn.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().fullName()));
        roleColumn.setCellValueFactory(cell -> new SimpleStringProperty(context.translateRole(cell.getValue().role())));
        emailColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().email() == null ? "walk-in" : cell.getValue().email()
        ));
        phoneColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().phone() == null ? "-" : cell.getValue().phone()
        ));
        addressColumn.setCellValueFactory(cell -> new SimpleStringProperty(context.formatAddress(cell.getValue())));
        statusColumn.setCellValueFactory(cell -> new SimpleBooleanProperty(cell.getValue().active()));
        statusColumn.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Boolean active, boolean empty) {
                super.updateItem(active, empty);
                if (empty || active == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    var badge = new Label(active ? context.text("users.active") : context.text("users.inactive"));
                    badge.getStyleClass().addAll("status-badge", active ? "status-completed" : "status-cancelled");
                    setText(null);
                    setGraphic(badge);
                }
            }
        });

        usersTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            toggleActiveButton.setDisable(newSel == null);
            editUserButton.setDisable(newSel == null);
        });

        // dvojklik na riadok rovno otvori upravu udajov
        usersTable.setRowFactory(tv -> {
            var row = new TableRow<User>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    openEditUserDialog(row.getItem());
                }
            });
            return row;
        });
    }

    private void configureFiltering() {
        filteredUsers = new FilteredList<>(masterUsers, u -> true);
        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilters());
        roleFilterComboBox.valueProperty().addListener((obs, oldVal, newVal) -> applyFilters());

        var sortedUsers = new SortedList<>(filteredUsers);
        sortedUsers.comparatorProperty().bind(usersTable.comparatorProperty());
        usersTable.setItems(sortedUsers);
    }

    private void applyFilters() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        User.Role selectedRole = roleFilterComboBox.getValue();

        filteredUsers.setPredicate(user -> {
            if (selectedRole != null && user.role() != selectedRole) {
                return false;
            }
            if (query.isEmpty()) {
                return true;
            }
            String idText = "#" + user.id();
            String fullName = user.fullName().toLowerCase(Locale.ROOT);
            String email = user.email() == null ? "" : user.email().toLowerCase(Locale.ROOT);
            String phone = user.phone() == null ? "" : user.phone().toLowerCase(Locale.ROOT);
            String address = SessionContext.INSTANCE.formatAddress(user).toLowerCase(Locale.ROOT);
            return idText.contains(query) || String.valueOf(user.id()).equals(query)
                    || fullName.contains(query) || email.contains(query)
                    || phone.contains(query) || address.contains(query);
        });
    }

    private void loadUsers() {
        hideError();
        var userDao = Factory.INSTANCE.getUserDao();
        masterUsers.setAll(isAdmin ? userDao.findAll() : userDao.findByRole(User.Role.CUSTOMER));
        applyFilters();
    }

    @FXML
    void onRefreshClicked() {
        loadUsers();
    }

    @FXML
    void onNewUserClicked() {
        hideError();
        var context = SessionContext.INSTANCE;
        try {
            var loader = new FXMLLoader(
                    getClass().getResource("/sk/upjs/ics/ui/CreateUserView.fxml"),
                    context.getBundle()
            );
            Parent pane = loader.load();
            CreateUserController controller = loader.getController();

            var stage = new Stage();
            stage.initOwner(ShicApp.getPrimaryStage());
            ShicApp.applyAppIcon(stage);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(context.text("users.createTitle"));
            stage.setMinWidth(480);
            stage.setMinHeight(600);

            var scene = new Scene(pane, 520, 640);
            context.applyTheme(scene);
            stage.setScene(scene);
            stage.showAndWait();

            if (controller.isCreated()) {
                loadUsers();
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to open create user dialog", e);
        }
    }

    @FXML
    void onEditUserClicked() {
        var selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            openEditUserDialog(selected);
        }
    }

    private void openEditUserDialog(User user) {
        hideError();
        var context = SessionContext.INSTANCE;
        if (!user.active()) {
            showError(context.text("users.errorEditInactive"));
            return;
        }
        try {
            var loader = new FXMLLoader(
                    getClass().getResource("/sk/upjs/ics/ui/EditUserView.fxml"),
                    context.getBundle()
            );
            Parent pane = loader.load();
            EditUserController controller = loader.getController();
            controller.setUser(user);

            var stage = new Stage();
            stage.initOwner(ShicApp.getPrimaryStage());
            ShicApp.applyAppIcon(stage);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(context.text("users.editTitle"));
            stage.setMinWidth(460);
            stage.setMinHeight(460);

            var scene = new Scene(pane, 500, 490);
            context.applyTheme(scene);
            stage.setScene(scene);
            stage.showAndWait();

            if (controller.isSaved()) {
                loadUsers();
                if (mainLayoutController != null) {
                    mainLayoutController.refreshHeader();
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to open edit user dialog", e);
        }
    }

    @FXML
    void onToggleActiveClicked() {
        hideError();
        var selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        var current = SessionContext.INSTANCE.getCurrentUser();
        if (current != null && Objects.equals(current.id(), selected.id())) {
            showError(SessionContext.INSTANCE.text("users.errorSelfDeactivate"));
            return;
        }

        var userDao = Factory.INSTANCE.getUserDao();
        try {
            if (selected.active()) {
                userDao.deactivate(selected.id());
            } else {
                userDao.reactivate(selected.id());
            }
            loadUsers();
        } catch (NotFoundException e) {
            showError(SessionContext.INSTANCE.translateError(e));
        }
    }

    private void hideError() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private static void setVisibleAndManaged(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
