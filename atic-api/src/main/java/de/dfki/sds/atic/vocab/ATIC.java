
package de.dfki.sds.atic.vocab;

import org.apache.jena.rdf.model.Property;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.rdf.model.ResourceFactory;

/**
 * ATIC Ontology.
 */
public class ATIC {

    public static final String NS = "urn:atic:ontology:";
    
    public static final Resource Test = ResourceFactory.createResource(NS + "Test");
    
    /*────────────────────────── Invex ───────────────────────────*/
    
    public static final Property score = ResourceFactory.createProperty(NS + "score");

    /*────────────────────────── Blob metadata ───────────────────────────*/

    public static final Property sha256    = ResourceFactory.createProperty(NS + "sha256");
    public static final Property mimeType  = ResourceFactory.createProperty(NS + "mimeType");
    public static final Property width     = ResourceFactory.createProperty(NS + "width");
    public static final Property height    = ResourceFactory.createProperty(NS + "height");

    /*─────────────────── RML execution metadata ──────────────────────────*/

    public static final Property stackTrace    = ResourceFactory.createProperty(NS + "stackTrace");
    public static final Property successful    = ResourceFactory.createProperty(NS + "successful");
    public static final Property defaultGraph  = ResourceFactory.createProperty(NS + "defaultGraph");
    public static final Property clearGraphs   = ResourceFactory.createProperty(NS + "clearGraphs");

}
