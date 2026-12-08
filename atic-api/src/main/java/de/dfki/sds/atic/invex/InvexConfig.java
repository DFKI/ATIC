package de.dfki.sds.atic.invex;

import java.io.Serializable;
import java.nio.file.Path;

public class InvexConfig implements Serializable {

    private static final long serialVersionUID = 5731927544892562350L;

    // __________________________________________________________________________
    // CONSTANTS
    // __________________________________________________________________________
    
    private static final String DEFAULT_CLASS_URI = "http://www.w3.org/2000/01/rdf-schema#Class";
    
    private static final String DEFAULT_SUBCLASS_PROPERTY_URI = "http://www.w3.org/2000/01/rdf-schema#subClassOf";
    
    private static final String DEFAULT_TYPE_PROPERTY_URI = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";
    
    private static final String[] DEFAULT_LABEL_PROPERTY_URIS = { "http://www.w3.org/2000/01/rdf-schema#label", "pimo:core#prefLabel" };
    
    private static final String[] DEFAULT_SEMANTIC_INDEXING_PROPERTY_URIS = {
            "http://www.w3.org/2000/01/rdf-schema#label", "pimo:core#prefLabel", "pimo:thing#wikiText", "pimo:thing#plainTextContent",
            "pimo:thing#firstName", "pimo:thing#lastName", "pimo:core#hiddenLabel", "pimo:thing#fileContent" };
    
    // __________________________________________________________________________
    // FIELDS: PATH OF DATA DIRECTORY
    // __________________________________________________________________________
    
    private Path dataDirectory;
    
    // __________________________________________________________________________
    // FIELDS: CLASSES, SUBCLASSES, TYPES AND LABELS
    // __________________________________________________________________________

    /**
     * Typically the URI of RDFS class.
     */
    private String classUri = DEFAULT_CLASS_URI;
    
    /**
     * Typically the URI of RDFS's subClassOf property.
     */
    private String subclassPropertyUri = DEFAULT_SUBCLASS_PROPERTY_URI;
    
    /**
     * Typically the URI of RDF's type property.
     */
    private String typePropertyUri = DEFAULT_TYPE_PROPERTY_URI;
    
    /**
     * Properties that are labels or label-like, i.e. they provide a name for an
     * entity - this typically is at least RDFS's label property.
     */
    private String[] labellikePropertyUris = DEFAULT_LABEL_PROPERTY_URIS;
    
    /**
     * Properties that should be indexed for semantic search.
     */
    private String[] semanticIndexingPropertyUris = DEFAULT_SEMANTIC_INDEXING_PROPERTY_URIS;
    
    // __________________________________________________________________________
    // FIELDS: (SEARCH) FACETS
    // __________________________________________________________________________

    /**
     * Properties to be excluded from (1-hop-neighborhood) facets. Typically these
     * relations signal a negative association between things, e.g.
     * hasDeclinedTopic.
     */
    private String[] propertiesExcludedFromFacets;


    // __________________________________________________________________________
    // FIELDS: INDEXING HINTS
    // __________________________________________________________________________

    /**
     * Hints to provide semantic information about a property. For example, a
     * property could look like time in millis but is actually an ID so
     * indexing/analyzing by time would be unnecessary.
     */
    private IndexingHint[] indexingHints;
    
    // __________________________________________________________________________
    // CONSTRUCTORS
    // __________________________________________________________________________

    public InvexConfig() {
    }

    // __________________________________________________________________________
    // SPECIAL GETTERS & SETTERS
    // __________________________________________________________________________

    public void setClassUri(String classUri) {
        if (classUri == null) {
            // do not allow null ==> fall back to default
            this.classUri = DEFAULT_CLASS_URI;
        } else {
            this.classUri = classUri;
        }
    }

    public void setSubclassPropertyUri(String subclassPropertyUri) {
        if (subclassPropertyUri == null) {
            // do not allow null ==> fall back to default
            this.subclassPropertyUri = DEFAULT_SUBCLASS_PROPERTY_URI;
        } else {
            this.subclassPropertyUri = subclassPropertyUri;
        }
    }

    public void setTypePropertyUri(String typePropertyUri) {
        if (typePropertyUri == null) {
            // do not allow null ==> fall back to default
            this.typePropertyUri = DEFAULT_TYPE_PROPERTY_URI;
        } else {
            this.typePropertyUri = typePropertyUri;
        }
    }

    public void setLabellikePropertyUris(String[] labellikePropertyUris) {
        if (labellikePropertyUris == null || labellikePropertyUris.length == 0) {
            // do not allow null or empty array ==> fall back to defaults
            this.labellikePropertyUris = DEFAULT_LABEL_PROPERTY_URIS;
        } else {
            this.labellikePropertyUris = labellikePropertyUris;
        }
    }
    
    public void setSemanticIndexingPropertyUris(String[] semanticIndexingPropertyUris) {
        if (semanticIndexingPropertyUris == null || semanticIndexingPropertyUris.length == 0) {
            // do not allow null or empty array ==> fall back to defaults
            this.semanticIndexingPropertyUris = DEFAULT_SEMANTIC_INDEXING_PROPERTY_URIS;
        } else {
            this.semanticIndexingPropertyUris = semanticIndexingPropertyUris;
        }
    }
    
    // __________________________________________________________________________
    // GETTERS & SETTERS
    // __________________________________________________________________________

    public String getClassUri() {
        return classUri;
    }

    public String getSubclassPropertyUri() {
        return subclassPropertyUri;
    }

    public String getTypePropertyUri() {
        return typePropertyUri;
    }

    public String[] getLabellikePropertyUris() {
        return labellikePropertyUris;
    }

    public String[] getPropertiesExcludedFromFacets() {
        return propertiesExcludedFromFacets;
    }

    public void setPropertiesExcludedFromFacets(String[] propertiesExcludedFromFacets) {
        this.propertiesExcludedFromFacets = propertiesExcludedFromFacets;
    }

    public IndexingHint[] getIndexingHints() {
        return indexingHints;
    }

    public void setIndexingHints(IndexingHint[] indexingHints) {
        this.indexingHints = indexingHints;
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }

    public void setDataDirectory(Path dataDirectory) {
        this.dataDirectory = dataDirectory;
    }

    public String[] getSemanticIndexingPropertyUris() {
        return semanticIndexingPropertyUris;
    }
}
