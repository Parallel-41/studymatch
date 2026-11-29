package pt.upt.studymatch.grouping.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;

import java.util.ArrayList;
import java.util.List;

/** One group of a generation: number, score (its coverage), best level per area and members. */
@Entity
@Table(name = "student_group")
public class StudentGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private int number;

    @Column(nullable = false)
    private double score;

    @Column(nullable = false, length = 1000)
    private String explanation;

    @ElementCollection
    @CollectionTable(name = "student_group_area", joinColumns = @JoinColumn(name = "group_id"))
    @OrderColumn(name = "position")
    @BatchSize(size = 50)
    private List<AreaSnapshot> areas = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "group_id", nullable = false)
    @OrderColumn(name = "position")
    @BatchSize(size = 50)
    private List<GroupMember> members = new ArrayList<>();

    protected StudentGroup() {
        // Required by JPA.
    }

    public StudentGroup(int number, double score, String explanation, List<AreaSnapshot> areas,
                        List<GroupMember> members) {
        if (members.isEmpty()) {
            throw new IllegalArgumentException("A group needs at least one member.");
        }
        this.number = number;
        this.score = score;
        this.explanation = explanation;
        this.areas = new ArrayList<>(areas);
        this.members = new ArrayList<>(members);
    }

    public Long getId() {
        return id;
    }

    public int getNumber() {
        return number;
    }

    public double getScore() {
        return score;
    }

    public String getExplanation() {
        return explanation;
    }

    public List<AreaSnapshot> getAreas() {
        return List.copyOf(areas);
    }

    public List<GroupMember> getMembers() {
        return List.copyOf(members);
    }
}
