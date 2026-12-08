package de.dfki.sds.atic.invex;

public enum IndexingDatatype {

    BOOLEAN, // {false,true} or {0,1} ==> cardinality of 2

    ID_NUMBER, // a unique integer to typically keep as is (may look like time in millis) ==> avoid temporal analysis
    ID_STRING, // a unique string to typically keep as is ==> avoid further analysis

    STRING_CATEGORY, // a closed and rather small set of strings , e.g. { "low", medium", "high" } ==> low cardinality
    STRING_TECHNICAL, // a "technical" string in formats like JSON, XML, ... ==> avoid applying NLP measures (at least w/o further parsing)
    
    TIME_IN_DATE_FORMAT, // e.g. 2026-10-13... ==> needs conversion to millis before applying temporal analysis
    TIME_IN_MILLIS // e.g. 1792744095715 ==> apply temporal analysis (directly)
}
