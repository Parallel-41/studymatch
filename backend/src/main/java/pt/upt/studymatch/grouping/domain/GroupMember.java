package pt.upt.studymatch.grouping.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;

import java.util.ArrayList;
import java.util.List;

/** A student inside a generated group, with the profile and explanation used at generation time. */
@Entity
@Table(name = "group_membership")
public class GroupMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "student_number", nullable = false, length = 50)
    private String studentNumber;

    @Column(name = "student_name", nullable = false)
    private String studentName;

    @Column(nullable = false, length = 500)
    private String explanation;

    @ElementCollection
    @CollectionTable(name = "group_membership_area", joinColumns = @JoinColumn(name = "membership_id"))
    @OrderColumn(name = "position")
    @BatchSize(size = 50)
    private List<AreaSnapshot> areas = new ArrayList<>();

    protected GroupMember() {
        // Required by JPA.
    }

    public GroupMember(Long studentId, String studentNumber, String studentName, String explanation,
                       List<AreaSnapshot> areas) {
        this.studentId = studentId;
        this.studentNumber = studentNumber;
        this.studentName = studentName;
        this.explanation = explanation;
        this.areas = new ArrayList<>(areas);
    }

    public Long getStudentId() {
        return studentId;
    }

    public String getStudentNumber() {
        return studentNumber;
    }

    public String getStudentName() {
        return studentName;
    }

    public String getExplanation() {
        return explanation;
    }

    public List<AreaSnapshot> getAreas() {
        return List.copyOf(areas);
    }
}
