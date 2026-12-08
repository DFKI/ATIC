package de.dfki.sds.atic.invex;

import java.io.Serializable;

public class CategorizedResults implements Serializable {

    private static final long serialVersionUID = 57782141529391559L;

    private String category;
    
    private ScoredID[] foundResourceIDs;
    
    public CategorizedResults() {
    }

    public CategorizedResults(String category, ScoredID[] foundResourceIDs) {
        this.category = category;
        this.foundResourceIDs = foundResourceIDs;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public ScoredID[] getFoundResourceIDs() {
        return foundResourceIDs;
    }

    public void setFoundResourceIDs(ScoredID[] foundResourceIDs) {
        this.foundResourceIDs = foundResourceIDs;
    }
}
