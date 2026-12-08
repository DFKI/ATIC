package de.dfki.sds.atic.invex;

public class ExternalComponents {

    private Embedder embedder;
    
    private Normalizer normalizer;
    
    public ExternalComponents() {
    }

    public Embedder getEmbedder() {
        return embedder;
    }

    public void setEmbedder(Embedder embedder) {
        this.embedder = embedder;
    }

    public Normalizer getNormalizer() {
        return normalizer;
    }

    public void setNormalizer(Normalizer normalizer) {
        this.normalizer = normalizer;
    }
}
