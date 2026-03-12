package com.organizer.util;

import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * Logger for operations.
 * Now refactored to also send log messages to the JavaFX UI thread.
 * Includes a test-safe switch.
 */
public class Logger {
    private static final String LOG_FILE = "organizer_log.txt";
    private static final String ERROR_FILE = "error_log.txt";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * This StringProperty will be bound to the TextArea in the GUI.
     * We only ever append to it.
     */
    private static final StringProperty logContent = new SimpleStringProperty();

    // --- NEW CODE [1/3] ---
    // This switch will be false by default, but set to true by our tests.
    private static boolean isTesting = false;

    // --- NEW CODE [2/3] ---
    /**
     * This is called by JUnit tests to prevent the logger from
     * calling JavaFX Platform code and crashing.
     */
    public static void setTesting(boolean testing) {
        isTesting = testing;
    }

    public static StringProperty logContentProperty() {
        return logContent;
    }

    public static void log(String message) {
        String fullMessage = "[" + LocalDateTime.now().format(FORMATTER) + "] " + message + "\n";
        write(LOG_FILE, fullMessage);
        appendToUI(fullMessage);
    }

    public static void logError(String message) {
        String fullMessage = "[" + LocalDateTime.now().format(FORMATTER) + "] ERROR: " + message + "\n";
        write(ERROR_FILE, fullMessage);
        appendToUI(fullMessage);
    }

    public static void logError(String message, Exception e) {
        String fullMessage = "[" + LocalDateTime.now().format(FORMATTER) + "] ERROR: " + message + " - " + e.toString() + "\n";
        write(ERROR_FILE, fullMessage);
        appendToUI(fullMessage);
    }

    /**
     * Safely appends a message to the UI log from any thread.
     */
    private static void appendToUI(String message) {
        // --- NEW CODE [3/3] ---
        // If we are testing, skip all JavaFX code.
        if (isTesting) {
            return;
        }

        // Platform.runLater ensures this code runs on the JavaFX Application Thread,
        // which is the only thread allowed to modify the UI.
        if (Platform.isFxApplicationThread()) {
            logContent.set(message); // We just set the new message to append
        } else {
            Platform.runLater(() -> logContent.set(message));
        }
    }

    private static synchronized void write(String file, String message) {
        try (FileWriter fw = new FileWriter(file, true)) {
            fw.write(message);
        } catch (IOException ex) {
            System.err.println("Log write failed: " + ex.getMessage());
        }
    }
}

