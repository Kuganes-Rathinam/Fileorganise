package com.organizer.task;

import com.organizer.model.FileOrganizer;
import com.organizer.model.FileOperation;
import com.organizer.model.OrganizationCriteria;
import javafx.concurrent.Task;

import java.util.List;

/**
 * A background task (worker) for running the file organization.
 * This runs on a separate thread to keep the UI responsive.
 * It extends Task<Integer>, meaning it will return an Integer (number of files moved).
 */
public class OrganizeTask extends Task<Integer> {

    private final FileOrganizer fileOrganizer;
    private final OrganizationCriteria criteria;

    public OrganizeTask(FileOrganizer fileOrganizer, OrganizationCriteria criteria) {
        this.fileOrganizer = fileOrganizer;
        this.criteria = criteria;
    }

    /**
     * The main work method. This is executed on a background thread.
     * DO NOT update the UI directly from here.
     */
    @Override
    protected Integer call() throws Exception {
        updateMessage("Starting organization...");
        
        // The FileOrganizer's organize method is now designed to be run
        // in a background task and accepts "callbacks" for progress.
        List<FileOperation> operations = fileOrganizer.organize(
            criteria,
            (message) -> {
                // This is a "lambda" passed to the organizer
                // so it can update the task's message.
                if (isCancelled()) return;
                updateMessage(message);
            },
            (progress) -> {
                // This lambda allows the organizer to update
                // the task's progress.
                if (isCancelled()) return;
                updateProgress(progress, 1.0);
            }
        );
        
        if (isCancelled()) {
             updateMessage("Organization cancelled.");
             // If cancelled, we must undo the partial operation
             fileOrganizer.undoOperations(operations);
             return 0;
        }

        // Save the completed operation to history
        fileOrganizer.saveOperationHistory(operations);
        
        updateMessage("Organization complete.");
        return operations.size();
    }
}
