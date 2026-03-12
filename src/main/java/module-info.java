/**
 * Defines the application module for the Java Platform Module System (JPMS).
 */
module com.organizer {
    // This module requires the following JavaFX modules
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;

    // This module requires the core Java logging module
    requires java.logging;

    // We must "open" our packages to the JavaFX FXML module.
    // This allows JavaFX to use reflection to inject values from the .fxml file
    // into your controller and to access model properties.
    opens com.organizer.controller to javafx.fxml;
    opens com.organizer.model to javafx.fxml;

    // We export the main package so the JavaFX launcher can start the app.
    exports com.organizer;
}
