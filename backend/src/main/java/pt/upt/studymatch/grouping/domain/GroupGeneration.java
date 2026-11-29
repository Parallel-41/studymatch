package pt.upt.studymatch.grouping.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** One run of the group formation for a context, persisted with everything needed to show it later. */
@Entity
@Table(name = "group_generation")
public class GroupGeneration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "context_id", nullable = false)
    private Long contextId;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @Column(nullable = false)
    private long seed;

    @Column(nullable = false)
    private double score;

    @Column(length = 255)
    private String warning;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "generation_id", nullable = false)
    @OrderBy("number")
    @BatchSize(size = 50)
    private List<StudentGroup> groups = new ArrayList<>();

    protected GroupGeneration() {
        // Required by JPA.
    }

    public GroupGeneration(Long contextId, Instant generatedAt, long seed, double score, String warning,
                           List<StudentGroup> groups) {
        if (groups.isEmpty()) {
            throw new IllegalArgumentException("A generation needs at least one group.");
        }
        this.contextId = contextId;
        this.generatedAt = generatedAt;
        this.seed = seed;
        this.score = score;
        this.warning = warning;
        this.groups = new ArrayList<>(groups);
    }

    public Long getId() {
        return id;
    }

    public Long getContextId() {
        return contextId;
    }

    public Instant getGeneratedAt() {
        return generatedAt;
    }

    public long getSeed() {
        return seed;
    }

    public double getScore() {
        return score;
    }

    public String getWarning() {
        return warning;
    }

    public List<StudentGroup> getGroups() {
        return List.copyOf(groups);
    }
}
