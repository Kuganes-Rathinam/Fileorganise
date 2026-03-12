package com.organizer.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class contains all unit tests for the FileOrganizer logic.
 */
class FileOrganizerTest {

    private FileOrganizer fileOrganizer;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        fileOrganizer = new FileOrganizer();
        fileOrganizer.setFolderPath(tempDir.toString());
    }

    private void createDummyFile(String filename) throws IOException {
        Files.createFile(tempDir.resolve(filename));
    }

    @Test
    void testOrganizeByType() throws IOException {
        // 1. Arrange
        createDummyFile("report.txt");
        createDummyFile("logo.png");
        createDummyFile("archive.zip");

        OrganizationCriteria criteria = new OrganizationCriteria(tempDir.toString());
        criteria.setSimpleMode(OrganizationCriteria.SimpleOrganizationMode.TYPE);

        // 2. Act
        List<FileOperation> ops = fileOrganizer.organize(criteria, msg -> {}, progress -> {});
        fileOrganizer.saveOperationHistory(ops); 

        // 3. Assert
        assertTrue(Files.exists(tempDir.resolve("Text")));
        assertTrue(Files.exists(tempDir.resolve("Images")));
        assertTrue(Files.exists(tempDir.resolve("Archives")));
        assertTrue(Files.exists(tempDir.resolve("Text/report.txt")));
        assertTrue(Files.exists(tempDir.resolve("Images/logo.png")));
        assertTrue(Files.exists(tempDir.resolve("Archives/archive.zip")));
        assertFalse(Files.exists(tempDir.resolve("report.txt")));
        assertFalse(Files.exists(tempDir.resolve("logo.png")));
        assertTrue(fileOrganizer.canUndo());
    }

    @Test
    void testUndoLastOperation() throws IOException {
        // 1. Arrange
        createDummyFile("report.txt");
        createDummyFile("logo.png");
        
        OrganizationCriteria criteria = new OrganizationCriteria(tempDir.toString());
        criteria.setSimpleMode(OrganizationCriteria.SimpleOrganizationMode.TYPE);
        
        List<FileOperation> ops = fileOrganizer.organize(criteria, msg -> {}, progress -> {});
        fileOrganizer.saveOperationHistory(ops);
        
        assertTrue(Files.exists(tempDir.resolve("Text/report.txt")));
        assertFalse(Files.exists(tempDir.resolve("report.txt")));

        // 2. Act
        int filesRestored = fileOrganizer.undoLastOperation(progress -> {});

        // 3. Assert
        assertEquals(2, filesRestored); 
        assertFalse(fileOrganizer.canUndo());
        assertTrue(Files.exists(tempDir.resolve("report.txt")));
        assertTrue(Files.exists(tempDir.resolve("logo.png")));
        assertFalse(Files.exists(tempDir.resolve("Text/report.txt")));
        assertFalse(Files.exists(tempDir.resolve("Images/logo.png")));
    }

    /**
     * Test the new "Combined Organization" feature.
     */
    @Test
    void testCombinedOrganization() throws IOException {
        // 1. Arrange
        createDummyFile("song.mp3"); 

        OrganizationCriteria criteria = new OrganizationCriteria(tempDir.toString());
        criteria.setCombineRules(true);
        criteria.setOrganizeByType(true); // <-- THIS IS THE FIX
        criteria.setOrganizeBySize(true); 
        criteria.setOrganizeByDate(false);

        // 2. Act
        List<FileOperation> ops = fileOrganizer.organize(criteria, msg -> {}, progress -> {});

        // 3. Assert
        assertTrue(Files.exists(tempDir.resolve("Audio")));
        assertTrue(Files.exists(tempDir.resolve("Audio/Small (Under 1MB)")));
        assertTrue(Files.exists(tempDir.resolve("Audio/Small (Under 1MB)/song.mp3")));
        assertFalse(Files.exists(tempDir.resolve("song.mp3")));
    }
}

