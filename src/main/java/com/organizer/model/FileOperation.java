package com.organizer.model;

/**
 * FileOperation stores operation details for undo.
 * (This class is unchanged from your original code).
 */
public class FileOperation {
    String fileName, originalPath, newPath;

    public FileOperation(String fileName, String originalPath, String newPath) {
        this.fileName = fileName;
        this.originalPath = originalPath;
        this.newPath = newPath;
    }
}
