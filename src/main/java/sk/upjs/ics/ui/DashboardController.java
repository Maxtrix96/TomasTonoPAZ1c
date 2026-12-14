package sk.upjs.ics.ui;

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
import javafx.scene.control.CheckBox;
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
import sk.upjs.ics.ShicApp;
import sk.upjs.ics.devices.Device;
import sk.upjs.ics.orders.Order;
import sk.upjs.ics.users.User;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Kontroler prehladu zakaziek s filtrovanim podla role, stavu a hladaneho textu.
 */
public class DashboardController {

    @FXML
    private Label subtitleLabel;
    @FXML
    private TextField searchField;
    @FXML
    private ComboBox<Order.OrderStatus> statusFilterComboBox;
    @FXML
    private CheckBox onlyUnassignedCheckBox;
    @FXML
    private CheckBox includeUnassignedCheckBox;
    @FXML
    private Button openDetailButton;
    @FXML
    private Button newOrderButton;

    @FXML
    private TableView<Order> ordersTable;
    @FXML
    private TableColumn<Order, String> codeColumn;
    @FXML
    private TableColumn<Order, String> deviceColumn;
    @FXML
    private TableColumn<Order, String> customerColumn;
    @FXML
    private TableColumn<Order, String> technicianColumn;
    @FXML
    private TableColumn<Order, String> serviceColumn;
    @FXML
    private TableColumn<Order, Order.OrderStatus> statusColumn;
    @FXML
    private TableColumn<Order, String> createdColumn;
    @FXML
    private TableColumn<Order, Double> priceColumn;

    private final ObservableList<Order> masterOrders = FXCollections.observableArrayList();
    private FilteredList<Order> filteredOrders;

    // lokalna cache pre rychle zobrazenie nazvov bez N+1 dotazov do DB
    private Map<Long, Device> devicesById = Map.of();
    private Map<Long, String> deviceTypesById = Map.of();
    private Map<Long, User> usersById = Map.of();

    private MainLayoutController mainLayoutController;

    public void setMainLayoutController(MainLayoutController mainLayoutController) {
        this.mainLayoutController = mainLayoutController;
    }

    @FXML
    void initialize() {
        configureRoleControls();
        configureStatusFilter();
        configureTableColumns();
        configureFiltering();
        loadData();
    }

    private void configureRoleControls() {
        var context = SessionContext.INSTANCE;
        var user = context.getCurrentUser();
        if (user == null) {
            return;
        }

        switch (user.role()) {
            case CUSTOMER -> {
                subtitleLabel.setText(context.text("dashboard.subtitle.customer"));
                setVisibleAndManaged(onlyUnassignedCheckBox, false);
                setVisibleAndManaged(includeUnassignedCheckBox, false);
            }
            case TECHNICIAN -> {
                subtitleLabel.setText(context.text("dashboard.subtitle.technician"));
                setVisibleAndManaged(onlyUnassignedCheckBox, false);
                setVisibleAndManaged(includeUnassignedCheckBox, true);
                setVisibleAndManaged(newOrderButton, false);
            }
            case CUSTOMER_SERVICE_AGENT -> {
                subtitleLabel.setText(context.text("dashboard.subtitle.agent"));
                setVisibleAndManaged(onlyUnassignedCheckBox, true);
                setVisibleAndManaged(includeUnassignedCheckBox, false);
            }
            case ADMIN -> {
                subtitleLabel.setText(context.text("dashboard.subtitle.admin"));
                setVisibleAndManaged(onlyUnassignedCheckBox, true);
                setVisibleAndManaged(includeUnassignedCheckBox, false);
            }
        }

        onlyUnassignedCheckBox.selectedProperty().addListener((obs, oldVal, newVal) -> loadData());
        includeUnassignedCheckBox.selectedProperty().addListener((obs, oldVal, newVal) -> loadData());
    }

    private void configureStatusFilter() {
        var context = SessionContext.INSTANCE;
        var statuses = FXCollections.<Order.OrderStatus>observableArrayList();
        statuses.add(null); // null znamena "Vsetky stavy"
        statuses.addAll(Order.OrderStatus.values());
        statusFilterComboBox.setItems(statuses);
        statusFilterComboBox.setValue(null);

        statusFilterComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Order.OrderStatus status) {
                return status == null ? context.text("dashboard.allStatuses") : context.translateStatus(status);
            }

            @Override
            public Order.OrderStatus fromString(String string) {
                return null;
            }
        });
    }

    private void configureTableColumns() {
        var context = SessionContext.INSTANCE;
        ordersTable.setPlaceholder(new Label(context.text("dashboard.empty")));

        codeColumn.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().trackingCode()));
        deviceColumn.setCellValueFactory(cell -> new SimpleStringProperty(formatDevice(cell.getValue().deviceId())));
        customerColumn.setCellValueFactory(cell -> new SimpleStringProperty(formatUser(cell.getValue().customerId(), "-")));
        technicianColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                formatTechnician(cell.getValue().technicianId(), context.text("dashboard.unassigned"))
        ));
        technicianColumn.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean empty) {
                super.updateItem(text, empty);
                getStyleClass().remove("inactive-tech-cell");
                if (empty || text == null) {
                    setText(null);
                } else {
                    setText(text);
                    var row = getTableRow();
                    var order = row == null ? null : row.getItem();
                    if (isOpenOrderWithInactiveTechnician(order)) {
                        getStyleClass().add("inactive-tech-cell");
                    }
                }
            }
        });
        serviceColumn.setCellValueFactory(cell -> new SimpleStringProperty(
                context.translateServiceType(cell.getValue().typeOfService())
        ));
        statusColumn.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().orderStatus()));
        statusColumn.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Order.OrderStatus status, boolean empty) {
                super.updateItem(status, empty);
                getStyleClass().removeAll(SessionContext.STATUS_CSS_CLASSES);
                getStyleClass().remove("status-badge");
                if (empty || status == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    var badge = new Label(context.translateStatus(status));
                    badge.getStyleClass().addAll("status-badge", SessionContext.statusCssClass(status));
                    setText(null);
                    setGraphic(badge);
                }
            }
        });
        createdColumn.setCellValueFactory(cell -> {
            var date = cell.getValue().dateOfCreation();
            return new SimpleStringProperty(date == null ? "-" : date.toString());
        });
        priceColumn.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().price()));
        priceColumn.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Double price, boolean empty) {
                super.updateItem(price, empty);
                if (empty) {
                    setText(null);
                } else {
                    setText(price == null
                            ? context.text("tracking.pricePending")
                            : String.format(Locale.US, "%.2f EUR", price));
                }
            }
        });

        ordersTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) ->
                openDetailButton.setDisable(newSel == null));

        // dvojklik na riadok rovno otvori detail zakazky
        ordersTable.setRowFactory(tv -> {
            var row = new TableRow<Order>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    openOrderDetail(row.getItem());
                }
            });
            return row;
        });
    }

    private void configureFiltering() {
        filteredOrders = new FilteredList<>(masterOrders, order -> true);
        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilters());
        statusFilterComboBox.valueProperty().addListener((obs, oldVal, newVal) -> applyFilters());

        var sortedOrders = new SortedList<>(filteredOrders);
        sortedOrders.comparatorProperty().bind(ordersTable.comparatorProperty());
        ordersTable.setItems(sortedOrders);
    }

    private void applyFilters() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        Order.OrderStatus selectedStatus = statusFilterComboBox.getValue();

        filteredOrders.setPredicate(order -> {
            if (selectedStatus != null && order.orderStatus() != selectedStatus) {
                return false;
            }
            if (query.isEmpty()) {
                return true;
            }
            String code = order.trackingCode() == null ? "" : order.trackingCode().toLowerCase(Locale.ROOT);
            String device = formatDevice(order.deviceId()).toLowerCase(Locale.ROOT);
            String customer = formatUser(order.customerId(), "").toLowerCase(Locale.ROOT);
            String tech = formatUser(order.technicianId(), "").toLowerCase(Locale.ROOT);
            return code.contains(query) || device.contains(query) || customer.contains(query) || tech.contains(query);
        });
    }

    public void loadData() {
        var user = SessionContext.INSTANCE.getCurrentUser();
        if (user == null) {
            masterOrders.clear();
            return;
        }

        // nacitame aktualne lookup mapy pre zariadenia a pouzivatelov
        var deviceDao = Factory.INSTANCE.getDeviceDao();
        var userDao = Factory.INSTANCE.getUserDao();
        var orderDao = Factory.INSTANCE.getOrderDao();

        deviceTypesById = deviceDao.findAllDeviceTypes();

        var deviceMap = new LinkedHashMap<Long, Device>();
        for (var device : deviceDao.findAll()) {
            deviceMap.put(device.id(), device);
        }
        devicesById = deviceMap;

        var userMap = new LinkedHashMap<Long, User>();
        for (var u : userDao.findAll()) {
            userMap.put(u.id(), u);
        }
        usersById = userMap;

        List<Order> loaded = switch (user.role()) {
            case CUSTOMER -> orderDao.findByCustomerId(user.id());
            case TECHNICIAN -> {
                var combined = new LinkedHashMap<Long, Order>();
                for (var o : orderDao.findByTechnicianId(user.id())) {
                    combined.put(o.id(), o);
                }
                if (includeUnassignedCheckBox.isSelected()) {
                    for (var o : orderDao.findUnassigned()) {
                        combined.putIfAbsent(o.id(), o);
                    }
                }
                yield List.copyOf(combined.values());
            }
            case CUSTOMER_SERVICE_AGENT, ADMIN -> onlyUnassignedCheckBox.isSelected()
                    ? orderDao.findUnassigned()
                    : orderDao.findAll();
        };

        masterOrders.setAll(loaded);
        applyFilters();
    }

    @FXML
    void onRefreshClicked() {
        loadData();
    }

    @FXML
    void onNewOrderClicked() {
        if (mainLayoutController != null) {
            mainLayoutController.showNamedView("newOrder");
        }
    }

    @FXML
    void onOpenDetailClicked() {
        var selected = ordersTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            openOrderDetail(selected);
        }
    }

    private void openOrderDetail(Order order) {
        var context = SessionContext.INSTANCE;
        try {
            var loader = new FXMLLoader(
                    getClass().getResource("/sk/upjs/ics/ui/OrderDetailView.fxml"),
                    context.getBundle()
            );
            Parent pane = loader.load();
            OrderDetailController controller = loader.getController();
            controller.setOrder(order);

            var stage = new Stage();
            stage.initOwner(ShicApp.getPrimaryStage());
            ShicApp.applyAppIcon(stage);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(context.text("detail.title") + " - " + order.trackingCode());
            stage.setMinWidth(860);
            stage.setMinHeight(660);

            var scene = new Scene(pane, 940, 720);
            context.applyTheme(scene);
            stage.setScene(scene);
            stage.showAndWait();

            if (controller.isSaved()) {
                loadData();
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to open order detail window", e);
        }
    }

    private String formatDevice(Long deviceId) {
        var device = devicesById.get(deviceId);
        if (device == null) {
            return "#" + deviceId;
        }
        String typeName = deviceTypesById.getOrDefault(device.typeOfDevice(), "");
        return device.brand() + " " + device.model() + (typeName.isBlank() ? "" : " (" + typeName + ")");
    }

    private String formatUser(Long userId, String fallback) {
        if (userId == null) {
            return fallback;
        }
        var user = usersById.get(userId);
        return user == null ? "#" + userId : user.fullName();
    }

    private String formatTechnician(Long userId, String fallback) {
        if (userId == null) {
            return fallback;
        }
        var user = usersById.get(userId);
        if (user == null) {
            return "#" + userId;
        }
        return user.active()
                ? user.fullName()
                : user.fullName() + " (" + SessionContext.INSTANCE.text("detail.inactiveTag") + ")";
    }

    private boolean isOpenOrderWithInactiveTechnician(Order order) {
        if (order == null || order.technicianId() == null) {
            return false;
        }
        if (order.orderStatus() == Order.OrderStatus.CANCELLED
                || order.orderStatus() == Order.OrderStatus.COMPLETED) {
            return false;
        }
        var tech = usersById.get(order.technicianId());
        return tech != null && !tech.active();
    }

    private static void setVisibleAndManaged(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
