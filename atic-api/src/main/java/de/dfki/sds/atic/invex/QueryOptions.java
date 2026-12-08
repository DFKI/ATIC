package de.dfki.sds.atic.invex;

import java.io.Serializable;

public class QueryOptions implements Serializable {

    private static final long serialVersionUID = -4985539998748702144L;

    //__________________________________________________________________________
    // FIELDS
    //__________________________________________________________________________
    
    private String queryProcessID;
    
    private String searchString;
    
    private String[] typeFilter;
    
    private String[] propertyFilter;
    
    private int userID;
    
    private int limit = 10;
    private int offset = 0;
    
    private boolean doSemanticSimilaritySearch;
    
    private boolean summarize;
    
    //__________________________________________________________________________
    // CONSTRUCTOR
    //__________________________________________________________________________
    
    public QueryOptions() {
    }

    //__________________________________________________________________________
    // GETTERS & SETTERS
    //__________________________________________________________________________

    public String getQueryProcessID() {
        return queryProcessID;
    }

    public void setQueryProcessID(String queryProcessID) {
        this.queryProcessID = queryProcessID;
    }

    public String getSearchString() {
        return searchString;
    }

    public void setSearchString(String searchString) {
        this.searchString = searchString;
    }

    public String[] getTypeFilter() {
        return typeFilter;
    }

    public void setTypeFilter(String[] typeFilter) {
        this.typeFilter = typeFilter;
    }

    public String[] getPropertyFilter() {
        return propertyFilter;
    }

    public void setPropertyFilter(String[] propertyFilter) {
        this.propertyFilter = propertyFilter;
    }

    public int getUserID() {
        return userID;
    }

    public void setUserID(int userID) {
        this.userID = userID;
    }

    public int getLimit() {
        return limit;
    }

    public void setLimit(int limit) {
        this.limit = limit;
    }

    public int getOffset() {
        return offset;
    }

    public void setOffset(int offset) {
        this.offset = offset;
    }

    public boolean isDoSemanticSimilaritySearch() {
        return doSemanticSimilaritySearch;
    }

    public void setDoSemanticSimilaritySearch(boolean doSemanticSimilaritySearch) {
        this.doSemanticSimilaritySearch = doSemanticSimilaritySearch;
    }

    public boolean isSummarize() {
        return summarize;
    }

    public void setSummarize(boolean summarize) {
        this.summarize = summarize;
    }
}
