package com.organizer.model;

import com.organizer.util.Logger;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Refactored core logic (the "M" in MVC).
 * This class is no longer static and holds the application's state (history).
 * Its methods are designed to be run in background tasks and provide progress.
 */
public class FileOrganizer {
    private String folderPath;
    private List<List<FileOperation>> operationHistory;
    private static final int MAX_HISTORY = 5;
    private static final Map<String, String> EXTENSION_MAP = createExtensionMap();

    public FileOrganizer() {
        // Load default path from config (or use a sensible default)
        Properties config = readConfiguration();
        this.folderPath = config.getProperty("default.folder.path", System.getProperty("user.home") + File.separator + "Downloads");
        this.operationHistory = new ArrayList<>();
        Logger.log("FileOrganizer initialized for folder: " + this.folderPath);
    }

    public String getFolderPath() { return folderPath; }
    public void setFolderPath(String folderPath) { this.folderPath = folderPath; }
    public boolean canUndo() { return !operationHistory.isEmpty(); }

    /**
     * Main organization method, called by OrganizeTask.
     * @param criteria The rules from the UI
     * @param messageUpdater A callback to update the UI's status message
     * @param progressUpdater A callback to update the UI's progress bar (0.0 to 1.0)
     * @return A list of file operations that were performed
     * @throws IOException
     */
    public List<FileOperation> organize(OrganizationCriteria criteria,
                                      Consumer<String> messageUpdater,
                                      DoubleConsumer progressUpdater) throws IOException {
        
        List<FileOperation> operations = new ArrayList<>();
        File[] files = getFiles();
        if (files == null || files.length == 0) {
            Logger.log("No files to organize.");
            messageUpdater.accept("No files found to organize.");
            progressUpdater.accept(1.0);
            return operations;
        }

        int totalFiles = files.length;
        for (int i = 0; i < totalFiles; i++) {
            File file = files[i];
            double progress = (double) (i + 1) / totalFiles;
            messageUpdater.accept("Processing (" + (i + 1) + "/" + totalFiles + "): " + file.getName());

            // Determine the destination subfolder name
            String targetSubFolder;
            if (criteria.isCombineRules()) {
                targetSubFolder = getCombinedCategory(file, criteria);
            } else {
                targetSubFolder = getSimpleCategory(file, criteria.getSimpleMode());
            }

            // Move the file
            FileOperation op = createAndMoveFile(file, targetSubFolder);
            if (op != null) {
                operations.add(op);
            }
            progressUpdater.accept(progress);
        }
        
        Logger.log("Organization preview complete. Files to move: " + operations.size());
        return operations;
    }

    /**
     * Saves a list of operations to the undo history.
     */
    public void saveOperationHistory(List<FileOperation> operations) {
        if (!operations.isEmpty()) {
            operationHistory.add(operations);
            if (operationHistory.size() > MAX_HISTORY) {
                operationHistory.remove(0);
            }
            Logger.log("Operation saved to undo history.");
        }
    }

    /**
     * Undoes the last operation. Designed for a background task.
     * @param progressUpdater Callback for progress (0.0 to 1.0)
     * @return Number of files restored
     */
    public int undoLastOperation(DoubleConsumer progressUpdater) {
        if (operationHistory.isEmpty()) {
            Logger.log("No operations to undo.");
            return 0;
        }

        List<FileOperation> lastOps = operationHistory.remove(operationHistory.size() - 1);
        Logger.log("Undoing last operation...");
        return undoOperations(lastOps, progressUpdater);
    }
    
    /**
     * Undoes a specific list of operations. Used by task cancellation.
     */
    public void undoOperations(List<FileOperation> operations) {
         undoOperations(operations, p -> {}); // No progress update
    }
    
    /**
     * Private helper for undo logic
     */
    public int undoOperations(List<FileOperation> ops, DoubleConsumer progressUpdater) {
        int restored = 0;
        int totalOps = ops.size();
        if (totalOps == 0) {
            progressUpdater.accept(1.0);
            return 0;
        }
        
        for (int i = 0; i < totalOps; i++) {
            FileOperation op = ops.get(i);
            try {
                Path source = Paths.get(op.newPath);
                Path dest = Paths.get(op.originalPath);
                if (Files.exists(source)) {
                    // Ensure parent directory of original path exists
                    Files.createDirectories(dest.getParent()); 
                    Files.move(source, dest, StandardCopyOption.REPLACE_EXISTING);
                    restored++;
                }
            } catch (IOException e) {
                Logger.logError("Failed to restore: " + op.fileName, e);
            }
            progressUpdater.accept((double)(i + 1) / totalOps);
        }

        Logger.log("Undo completed. Files restored: " + restored);
        return restored;
    }


    /**
     * Creates a backup. Designed for a background task.
     * @param messageUpdater Callback for status messages
     * @param progressUpdater Callback for progress (0.0 to 1.0)
     * @return Path to the created backup
     * @throws IOException
     */
    public String createBackup(Consumer<String> messageUpdater, DoubleConsumer progressUpdater) throws IOException {
        messageUpdater.accept("Creating backup...");
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path backupPath = Paths.get(folderPath).getParent().resolve("backup_" + timestamp);

        File[] files = getFiles();
        if (files == null || files.length == 0) {
            Logger.log("No files to backup.");
            messageUpdater.accept("No files to backup.");
            return "No files";
        }

        Files.createDirectories(backupPath);
        int totalFiles = files.length;

        for (int i = 0; i < totalFiles; i++) {
            File file = files[i];
            Path dest = backupPath.resolve(file.getName());
            Files.copy(file.toPath(), dest, StandardCopyOption.REPLACE_EXISTING);
            messageUpdater.accept("Backing up (" + (i + 1) + "/" + totalFiles + "): " + file.getName());
            progressUpdater.accept((double)(i + 1) / totalFiles);
        }

        Logger.log("Backup created at: " + backupPath);
        return backupPath.toString();
    }
    
    /**
     * Gets a list of available backup folder names.
     */
    public List<String> getAvailableBackups() {
        try {
            Path parentPath = Paths.get(folderPath).getParent();
            if (parentPath == null || !Files.exists(parentPath)) {
                return Collections.emptyList();
            }
            try (Stream<Path> stream = Files.list(parentPath)) {
                return stream
                    .filter(path -> Files.isDirectory(path) && path.getFileName().toString().startsWith("backup_"))
                    .map(path -> path.getFileName().toString())
                    .sorted(Comparator.reverseOrder())
                    .collect(Collectors.toList());
            }
        } catch (Exception e) {
            Logger.logError("Failed to find backups", e);
            return Collections.emptyList();
        }
    }

    /**
     * Restores a backup. Designed for a background task.
     * @param backupName The name of the backup folder to restore
     * @param progressUpdater Callback for progress (0.0 to 1.0)
     * @return Number of files restored
     * @throws IOException
     */
    public int restoreFromBackup(String backupName, DoubleConsumer progressUpdater) throws IOException {
        Path backupDir = Paths.get(folderPath).getParent().resolve(backupName);
        
        File[] backupFiles;
        try (Stream<Path> stream = Files.list(backupDir)) {
             backupFiles = stream
                .filter(Files::isRegularFile)
                .map(Path::toFile)
                .toArray(File[]::new);
        }

        if (backupFiles.length == 0) {
            Logger.log("No files in backup: " + backupName);
            return 0;
        }

        int restored = 0;
        int totalFiles = backupFiles.length;
        for (int i = 0; i < totalFiles; i++) {
            File file = backupFiles[i];
            Path dest = Paths.get(folderPath, file.getName());
            Files.copy(file.toPath(), dest, StandardCopyOption.REPLACE_EXISTING);
            restored++;
            progressUpdater.accept((double)(i + 1) / totalFiles);
        }

        Logger.log("Restored " + restored + " files from backup: " + backupName);
        return restored;
    }


    // --- Private Helper Methods ---

    private File[] getFiles() {
        File folder = new File(folderPath);
        if (!folder.exists() || !folder.isDirectory()) {
            Logger.logError("Folder invalid: " + folderPath);
            return null;
        }
        return folder.listFiles(File::isFile);
    }
    
    private String getSimpleCategory(File file, OrganizationCriteria.SimpleOrganizationMode mode) {
        switch (mode) {
            case TYPE: return getCategoryByType(file);
            case SIZE: return getCategoryBySize(file);
            case DATE: return getCategoryByDate(file);
            default: return "Other";
        }
    }

    private String getCombinedCategory(File file, OrganizationCriteria criteria) {
        List<String> pathParts = new ArrayList<>();
        // Apply in a specific order for a clean hierarchy
        if (criteria.isOrganizeByType()) {
            pathParts.add(getCategoryByType(file));
        }
        if (criteria.isOrganizeByDate()) {
            pathParts.add(getCategoryByDate(file));
        }
        if (criteria.isOrganizeBySize()) {
            pathParts.add(getCategoryBySize(file));
        }
        
        if(pathParts.isEmpty()) return "Organized"; // Fallback
        
        // Join parts with the file separator (e.g., "Images/2023-10/Small")
        return String.join(File.separator, pathParts);
    }

    private String getCategoryByType(File file) {
        String ext = getFileExtension(file.getName());
        return EXTENSION_MAP.getOrDefault(ext.toLowerCase(), "Other");
    }

    private String getCategoryBySize(File file) {
        long size = file.length();
        if (size < 1024 * 1024) return "Small (Under 1MB)";
        else if (size < 100 * 1024 * 1024) return "Medium (1MB - 100MB)";
        else if (size < 1024 * 1024 * 1024) return "Large (100MB - 1GB)";
        else return "Huge (Over 1GB)";
    }

    private String getCategoryByDate(File file) {
        long lastModifiedMillis = file.lastModified();
        LocalDate date = Instant.ofEpochMilli(lastModifiedMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate();
        return date.format(DateTimeFormatter.ofPattern("yyyy-MM (YYYY MMMM)"));
    }

    private FileOperation createAndMoveFile(File file, String folderName) {
        try {
            Path destDir = Paths.get(folderPath, folderName);
            Files.createDirectories(destDir);
            
            // Handle name conflicts by adding a number
            Path destPath = destDir.resolve(file.getName());
            int counter = 1;
            String originalName = file.getName();
            String baseName = originalName;
            String ext = "";
            int dotIndex = originalName.lastIndexOf('.');
            if(dotIndex > 0) {
                baseName = originalName.substring(0, dotIndex);
                ext = originalName.substring(dotIndex);
            }
            
            while(Files.exists(destPath)) {
                String newName = baseName + " (" + (counter++) + ")" + ext;
                destPath = destDir.resolve(newName);
            }

            String originalPath = file.getAbsolutePath();
            String newPath = destPath.toString();

            Files.move(file.toPath(), destPath, StandardCopyOption.REPLACE_EXISTING);
            Logger.log("Moved: " + file.getName() + " -> " + folderName);
            return new FileOperation(destPath.getFileName().toString(), originalPath, newPath);

        } catch (IOException e) {
            Logger.logError("Failed moving: " + file.getName(), e);
            return null;
        }
    }
    
    public static Properties readConfiguration() {
        Properties config = new Properties();
        Path configPath = Paths.get("config.properties");
        
        if (Files.exists(configPath)) {
             try (var in = Files.newInputStream(configPath)) {
                config.load(in);
                Logger.log("Config loaded.");
            } catch (IOException e) {
                Logger.logError("Config load failed", e);
            }
        } else {
             Logger.log("No config file found, using defaults.");
        }
        
        // Ensure default is set if not in config
        config.putIfAbsent("default.folder.path", System.getProperty("user.home") + File.separator + "Downloads");
        return config;
    }

    private static String getFileExtension(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot > 0 && lastDot < fileName.length() - 1) return fileName.substring(lastDot + 1);
        return "noextension";
    }

    private static Map<String, String> createExtensionMap() {
        Map<String, String> map = new HashMap<>();
        map.put("txt", "Text"); map.put("md", "Text"); map.put("log", "Text");
        map.put("doc", "Documents"); map.put("docx", "Documents"); map.put("odt", "Documents");
        map.put("pdf", "PDFs");
        map.put("jpg", "Images"); map.put("jpeg", "Images"); map.put("png", "Images");
        map.put("gif", "Images"); map.put("bmp", "Images"); map.put("svg", "Images");
        map.put("mp4", "Videos"); map.put("avi", "Videos"); map.put("mov", "Videos"); map.put("mkv", "Videos");
        map.put("mp3", "Audio"); map.put("wav", "Audio"); map.put("flac", "Audio");
        map.put("zip", "Archives"); map.put("rar", "Archives"); map.put("7z", "Archives");
        map.put("java", "Code"); map.put("js", "Code"); map.put("html", "Code");
        map.put("css", "Code"); map.put("py", "Code"); map.put("cpp", "Code");
        map.put("exe", "Applications"); map.put("msi", "Applications");
        return map;
    }
}
