package com.organizer.model;

/**
 * A data-holding class (POJO) that stores the organization settings
 * selected by the user in the GUI.
 */
public class OrganizationCriteria {

    public enum SimpleOrganizationMode {
        TYPE, SIZE, DATE
    }


    
    private final String folderPath;
    private boolean combineRules = false;
    private boolean organizeByType = false;
    private boolean organizeBySize = false;
    private boolean organizeByDate = false;
    private SimpleOrganizationMode simpleMode = SimpleOrganizationMode.TYPE;

    public OrganizationCriteria(String folderPath) {
        this.folderPath = folderPath;
    }

    // --- Getters and Setters ---

    public String getFolderPath() {
        return folderPath;
    }

    public boolean isCombineRules() {
        return combineRules;
    }

    public void setCombineRules(boolean combineRules) {
        this.combineRules = combineRules;
    }

    public boolean isOrganizeByType() {
        return organizeByType;
    }

    public void setOrganizeByType(boolean organizeByType) {
        this.organizeByType = organizeByType;
    }

    public boolean isOrganizeBySize() {
        return organizeBySize;
    }

    public void setOrganizeBySize(boolean organizeBySize) {
        this.organizeBySize = organizeBySize;
    }

    public boolean isOrganizeByDate() {
        return organizeByDate;
    }

    public void setOrganizeByDate(boolean organizeByDate) {
        this.organizeByDate = organizeByDate;
    }

    public SimpleOrganizationMode getSimpleMode() {
        return simpleMode;
    }

    public void setSimpleMode(SimpleOrganizationMode simpleMode) {
        this.simpleMode = simpleMode;
    }
}
