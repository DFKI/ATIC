package de.dfki.sds.atic.invex;

import java.io.Serializable;

public class IndexingHint implements Serializable {

    private static final long serialVersionUID = -385782538277636866L;

    private String property;
    
    private IndexingDatatype indexingDatatype;
    
    public IndexingHint() {
    }
    
    public IndexingHint(String property, IndexingDatatype indexingDatatype) {
        this.property = property;
        this.indexingDatatype = indexingDatatype;
    }

    public String getProperty() {
        return property;
    }

    public void setProperty(String property) {
        this.property = property;
    }

    public IndexingDatatype getIndexingDatatype() {
        return indexingDatatype;
    }

    public void setIndexingDatatype(IndexingDatatype indexingDatatype) {
        this.indexingDatatype = indexingDatatype;
    }
}
