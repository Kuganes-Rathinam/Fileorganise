package com.organizer.controller;

import com.organizer.model.FileOrganizer;
import com.organizer.model.OrganizationCriteria;
import com.organizer.task.OrganizeTask;
import com.organizer.util.Logger;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;

import java.io.File;
import java.util.List;
import java.util.Optional;

/**
 * The Controller for MainWindow.fxml (the "C" in MVC).
 * This class contains all the logic to handle user interactions
 * from the GUI, and then delegates the work to the Model (FileOrganizer).
 */
public class MainWindowController {

    // --- FXML UI Components ---
    // These fields are automatically injected by the FXMLLoader
    // based on the fx:id attributes in the FXML file.
    @FXML private TextField directoryPathField;
    @FXML private Button startButton;
    @FXML private Button undoButton;
    @FXML private MenuItem undoMenuItem;

    @FXML private RadioButton simpleModeRadio;
    @FXML private RadioButton combinedModeRadio;
    @FXML private VBox simpleOptionsBox;
    @FXML private VBox combinedOptionsBox;
    @FXML private ToggleGroup organizationModeToggle;
    @FXML private ToggleGroup simpleOrganizationTypeToggle;
    
    @FXML private RadioButton organizeByTypeRadio;
    @FXML private RadioButton organizeBySizeRadio;
    @FXML private RadioButton organizeByDateRadio;

    @FXML private CheckBox combineByTypeCheck;
    @FXML private CheckBox combineByDateCheck;
    @FXML private CheckBox combineBySizeCheck;

    @FXML private TextArea logTextArea;
    @FXML private Label statusLabel;
    @FXML private ProgressBar progressBar;

    // --- Model ---
    private FileOrganizer fileOrganizer;

    /**
     * This method is called by the FXMLLoader after all @FXML fields are injected.
     * It's the perfect place to initialize the UI and bind properties.
     */
    @FXML
    public void initialize() {
        // Initialize the core logic model
        fileOrganizer = new FileOrganizer();
        
        // Bind the log text area to the Logger's output
        // This ensures any log message appears in the GUI
        Logger.logContentProperty().addListener((obs, oldVal, newVal) -> {
            logTextArea.appendText(newVal);
        });
        
        // Add listeners to toggle the enable/disable state of the option boxes
        organizationModeToggle.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            boolean isCombined = (newToggle == combinedModeRadio);
            combinedOptionsBox.setDisable(!isCombined);
            simpleOptionsBox.setDisable(isCombined);
        });

        // Add a listener to the directory path field
        // The "Start" button should only be enabled if a directory is selected.
        directoryPathField.textProperty().addListener((obs, oldVal, newVal) -> {
            boolean hasPath = (newVal != null && !newVal.trim().isEmpty());
            startButton.setDisable(!hasPath);
        });

        // Set the initial undo state
        updateUndoState();
        Logger.log("Controller initialized. Ready.");
    }

    /**
     * Handles the "Browse..." button click.
     * Opens a DirectoryChooser to select the target folder.
     */
    @FXML
    private void handleBrowseDirectory() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Select Target Directory");
        File defaultDirectory = new File(System.getProperty("user.home"));
        chooser.setInitialDirectory(defaultDirectory);
        File selectedDirectory = chooser.showDialog(directoryPathField.getScene().getWindow());

        if (selectedDirectory != null) {
            directoryPathField.setText(selectedDirectory.getAbsolutePath());
            fileOrganizer.setFolderPath(selectedDirectory.getAbsolutePath()); // Update the organizer
            Logger.log("Selected directory: " + selectedDirectory.getAbsolutePath());
        }
    }

    /**
     * Handles the "Start Organization" button click.
     * This method creates and starts a background Task.
     */
    @FXML
    private void handleStartOrganization() {
        // 1. Get the folder path
        String folderPath = directoryPathField.getText();
        if (folderPath == null || folderPath.trim().isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "No Directory", "Please select a directory to organize.");
            return;
        }

        // 2. Build the criteria object from the UI
        OrganizationCriteria criteria = new OrganizationCriteria(folderPath);
        if (combinedModeRadio.isSelected()) {
            criteria.setCombineRules(true);
            criteria.setOrganizeByType(combineByTypeCheck.isSelected());
            criteria.setOrganizeByDate(combineByDateCheck.isSelected());
            criteria.setOrganizeBySize(combineBySizeCheck.isSelected());
            
            if (!criteria.isOrganizeByType() && !criteria.isOrganizeByDate() && !criteria.isOrganizeBySize()) {
                showAlert(Alert.AlertType.WARNING, "No Rules", "Please select at least one rule for combined mode.");
                return;
            }
        } else {
            criteria.setCombineRules(false);
            if (organizeByTypeRadio.isSelected()) {
                criteria.setSimpleMode(OrganizationCriteria.SimpleOrganizationMode.TYPE);
            } else if (organizeBySizeRadio.isSelected()) {
                criteria.setSimpleMode(OrganizationCriteria.SimpleOrganizationMode.SIZE);
            } else if (organizeByDateRadio.isSelected()) {
                criteria.setSimpleMode(OrganizationCriteria.SimpleOrganizationMode.DATE);
            }
        }

        // 3. Create and run the background task
        OrganizeTask task = new OrganizeTask(fileOrganizer, criteria);
        runTask(task, "Organization complete.", "Organization failed.");
    }

    /**
     * Handles the "Undo" button click.
     */
    @FXML
    private void handleUndo() {
        // Create a simple background task for undo
        Task<Integer> undoTask = new Task<>() {
            @Override
            protected Integer call() throws Exception {
                updateMessage("Undoing last operation...");
                // This method is now designed to be run in the background
                return fileOrganizer.undoLastOperation(
                    (progress) -> updateProgress(progress, 1.0)
                );
            }
        };
        runTask(undoTask, "Undo complete.", "Undo failed.");
    }

    /**
     * Handles the "Backup" button click.
     */
    @FXML
    private void handleBackup() {
        Task<String> backupTask = new Task<>() {
            @Override
            protected String call() throws Exception {
                updateMessage("Creating backup...");
                return fileOrganizer.createBackup(
                    (msg) -> updateMessage(msg),
                    (progress) -> updateProgress(progress, 1.0)
                );
            }
        };
        runTask(backupTask, "Backup created successfully.", "Backup failed.");
    }

    /**
     * Handles the "Restore" button click.
     */
    @FXML
    private void handleRestore() {
        // 1. Find available backups
        List<String> backupNames = fileOrganizer.getAvailableBackups();
        if (backupNames.isEmpty()) {
            showAlert(Alert.AlertType.INFORMATION, "No Backups", "No backups found to restore.");
            return;
        }

        // 2. Show a dialog to choose one
        ChoiceDialog<String> dialog = new ChoiceDialog<>(backupNames.get(0), backupNames);
        dialog.setTitle("Restore from Backup");
        dialog.setHeaderText("Select a backup to restore");
        dialog.setContentText("Backup:");

        Optional<String> result = dialog.showAndWait();
        result.ifPresent(backupName -> {
            // 3. If one is chosen, run the restore task
            Task<Integer> restoreTask = new Task<>() {
                @Override
                protected Integer call() throws Exception {
                    updateMessage("Restoring from " + backupName + "...");
                    return fileOrganizer.restoreFromBackup(
                        backupName,
                        (progress) -> updateProgress(progress, 1.0)
                    );
                }
            };
            runTask(restoreTask, "Restore complete.", "Restore failed.");
        });
    }

    /**
     * Generic helper method to run any background task,
     * bind its progress, and handle success/failure.
     * @param task The task to run
     * @param successMessage Message on success
     * @param failureMessage Message on failure
     */
    private <V> void runTask(Task<V> task, String successMessage, String failureMessage) {
        // Bind UI components to task properties
        statusLabel.textProperty().bind(task.messageProperty());
        progressBar.progressProperty().bind(task.progressProperty());
        
        // Disable UI controls during task
        setUIBusy(true);

        // Define what happens on success
        task.setOnSucceeded(e -> {
            statusLabel.textProperty().unbind();
            progressBar.progressProperty().unbind();
            statusLabel.setText(successMessage);
            progressBar.setProgress(1.0);
            updateUndoState();
            setUIBusy(false);
            
            // Log the result if there is one
            V result = task.getValue();
            if (result != null) {
                Logger.log(successMessage + " Result: " + result.toString());
            }
        });

        // Define what happens on failure
        task.setOnFailed(e -> {
            statusLabel.textProperty().unbind();
            progressBar.progressProperty().unbind();
            statusLabel.setText(failureMessage);
            progressBar.setProgress(0.0);
            setUIBusy(false);
            
            // Log the error
            Throwable ex = task.getException();
            Logger.logError(failureMessage, (ex != null) ? (Exception) ex : new Exception("Unknown task failure"));
            showAlert(Alert.AlertType.ERROR, "Error", failureMessage + "\n" + (ex != null ? ex.getMessage() : ""));
        });

        // Start the task on a new background thread
        new Thread(task).start();
    }

    /**
     * Enables/disables UI controls while a task is running.
     * @param busy true if a task is running, false otherwise
     */
    private void setUIBusy(boolean busy) {
        startButton.setDisable(busy || directoryPathField.getText().trim().isEmpty());
        // Only disable undo if it was enabled in the first place
        if (fileOrganizer.canUndo()) {
            undoButton.setDisable(busy);
            undoMenuItem.setDisable(busy);
        }
    }
    
    /**
     * Checks the organizer and updates the Undo button's state.
     */
    private void updateUndoState() {
        boolean canUndo = fileOrganizer.canUndo();
        undoButton.setDisable(!canUndo);
        undoMenuItem.setDisable(!canUndo);
    }

    /**
     * Shows the "About" dialog.
     */
    @FXML
    private void handleAbout() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("About Smart File Organizer");
        alert.setHeaderText("Smart File Organizer v1.0");
        alert.setContentText("A JavaFX application to organize your files, with support for undo, backup, and restore.");
        alert.showAndWait();
    }

    /**
     * Exits the application.
     */
    @FXML
    private void handleExit() {
        Platform.exit();
    }
    
    /**
     * Helper to show a simple alert dialog.
     */
    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
