package de.dfki.sds.atic.invex;

import java.io.Serializable;
import org.json.JSONArray;
import org.json.JSONObject;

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

    //__________________________________________________________________________
    // FROM JSON
    //__________________________________________________________________________

    /**
     * Populates this instance from a JSON body.
     * userID is intentionally NOT set here — it comes from the auth context.
     *
     * @param json JSON object containing the body of a request
     */
    public void fromJson(JSONObject json) {

        if (json != null) {

            if (json.has("queryProcessID") && !json.isNull("queryProcessID")) {
                setQueryProcessID(json.getString("queryProcessID"));
            }

            if (json.has("searchString") && !json.isNull("searchString")) {
                setSearchString(json.getString("searchString"));
            }

            if (json.has("limit") && !json.isNull("limit")) {
                setLimit(json.getInt("limit"));
            }

            if (json.has("offset") && !json.isNull("offset")) {
                setOffset(json.getInt("offset"));
            }

            if (json.has("typeFilter") && !json.isNull("typeFilter")) {
                JSONArray arr = json.getJSONArray("typeFilter");
                String[] types = new String[arr.length()];
                for (int i = 0; i < arr.length(); i++) {
                    types[i] = arr.getString(i);
                }
                setTypeFilter(types);
            }

            if (json.has("propertyFilter") && !json.isNull("propertyFilter")) {
                JSONArray arr = json.getJSONArray("propertyFilter");
                String[] props = new String[arr.length()];
                for (int i = 0; i < arr.length(); i++) {
                    props[i] = arr.getString(i);
                }
                setPropertyFilter(props);
            }

            if (json.has("doSemanticSimilaritySearch") && !json.isNull("doSemanticSimilaritySearch")) {
                setDoSemanticSimilaritySearch(json.getBoolean("doSemanticSimilaritySearch"));
            }

            if (json.has("summarize") && !json.isNull("summarize")) {
                setSummarize(json.getBoolean("summarize"));
            }
        }
    }
}
