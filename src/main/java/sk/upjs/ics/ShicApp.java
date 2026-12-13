package sk.upjs.ics;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sk.upjs.ics.ui.SessionContext;

import java.io.IOException;

/**
 * Hlavna vstupna trieda JavaFX aplikacie SHIC.
 * Pri starte spusti DemoDataSeeder (len ak je DB prazdna) a nastavi jazyk + temu.
 */
public class ShicApp extends Application {

    private static final Logger logger = LoggerFactory.getLogger(ShicApp.class);
    private static Stage primaryStage;

    @Override
    public void start(Stage stage) throws Exception {
        primaryStage = stage;

        // pri prvom spusteni nad prazdnou DB vytvori 4 demo ucty a ukazkove zakazky
        try {
            DemoDataSeeder.seedIfEmpty();
        } catch (Exception e) {
            logger.error("Failed to connect to database during startup", e);
            var context = SessionContext.INSTANCE;
            var alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(context.text("error.db.title"));
            alert.setHeaderText(context.text("error.db.header"));
            alert.setContentText(context.text("error.db.body"));
            alert.showAndWait();
            Platform.exit();
            return;
        }

        stage.setMinWidth(860);
        stage.setMinHeight(580);
        loadMainLayout("tracking");
        stage.show();
    }

    /**
     * Znovu nacita hlavnu scenu s aktualnym ResourceBundle a CSS temou (prepnutie jazyka bez restartu).
     */
    public static void loadMainLayout(String initialView) throws IOException {
        var context = SessionContext.INSTANCE;
        var loader = new FXMLLoader(
                ShicApp.class.getResource("/sk/upjs/ics/ui/ShicApp.fxml"),
                context.getBundle()
        );
        Parent rootPane = loader.load();
        MainLayoutController controller = loader.getController();
        controller.showNamedView(initialView);

        if (primaryStage.getScene() == null) {
            var scene = new Scene(rootPane, 1220, 740);
            context.applyTheme(scene);
            primaryStage.setScene(scene);
        } else {
            primaryStage.getScene().setRoot(rootPane);
            context.applyTheme(primaryStage.getScene());
        }
        primaryStage.setTitle(context.text("app.title"));
    }

    public static Stage getPrimaryStage() {
        return primaryStage;
    }

    @Override
    public void stop() {
        // korektne zatvorenie HikariCP connection poolu pri ukonceni aplikacie
        Factory.INSTANCE.closeDataSource();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
