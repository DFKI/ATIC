package de.dfki.sds.atic.invex;

import java.io.Serializable;

public class ScoredID implements Serializable {

    private static final long serialVersionUID = -9123998432631163522L;

    private long id;
    
    private float score;
    
    public ScoredID() {
    }
    
    public ScoredID(long id) {
        this.id = id;
    }
    
    public ScoredID(long id, float score) {
        this.id = id;
        this.score = score;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder(32);
        sb.append(id).append("(").append(score).append(")");
        return sb.toString();
    }
    
    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public float getScore() {
        return score;
    }

    public void setScore(float score) {
        this.score = score;
    }
}
