package pt.upt.studymatch.grouping.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * One area level frozen at generation time, so old generations never change (brief §3.1).
 * {@code level == null} means "no data" (R9); {@code confidence} is only set for members.
 */
@Embeddable
public class AreaSnapshot {

    @Column(name = "area_code", nullable = false, length = 10)
    private String code;

    @Column(name = "area_name", nullable = false, length = 100)
    private String name;

    @Column(name = "level")
    private Double level;

    @Column(name = "confidence")
    private Double confidence;

    protected AreaSnapshot() {
        // Required by JPA.
    }

    public AreaSnapshot(String code, String name, Double level, Double confidence) {
        this.code = code;
        this.name = name;
        this.level = level;
        this.confidence = confidence;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public Double getLevel() {
        return level;
    }

    public Double getConfidence() {
        return confidence;
    }
}
