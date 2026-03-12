package com.organizer;

import com.organizer.util.Logger;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

/**
 * The main entry point for the Smart File Organizer GUI application.
 * This class replaces the old `SmartOrganizer` class with its `main` method.
 */
public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        try {
            // 1. Load the FXML file which defines the UI layout.
            FXMLLoader fxmlLoader = new FXMLLoader(MainApp.class.getResource("view/MainWindow.fxml"));
            Scene scene = new Scene(fxmlLoader.load(), 900, 600);

            // 2. Load the "fancy" CSS stylesheet.
            String cssPath = Objects.requireNonNull(MainApp.class.getResource("view/theme.css")).toExternalForm();
            scene.getStylesheets().add(cssPath);

            // 3. Set up the main window (Stage).
            primaryStage.setTitle("Smart File Organizer");

            // Optional: Add an application icon
            try (InputStream iconStream = MainApp.class.getResourceAsStream("view/icon.png")) {
                if (iconStream != null) {
                    primaryStage.getIcons().add(new Image(iconStream));
                }
            } catch (Exception e) {
                Logger.logError("Failed to load application icon", e);
            }

            primaryStage.setScene(scene);
            primaryStage.setMinWidth(800);
            primaryStage.setMinHeight(550);
            primaryStage.show();

            Logger.log("Application GUI started successfully.");

        } catch (IOException e) {
            Logger.logError("Failed to load main application window", e);
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        // This launches the JavaFX application.
        launch(args);
    }
}
