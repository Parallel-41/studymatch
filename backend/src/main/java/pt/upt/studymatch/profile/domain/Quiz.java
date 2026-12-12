package pt.upt.studymatch.profile.domain;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "quiz")
public class Quiz {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "area_code", nullable = false)
    private String areaCode;

    @Column(nullable = false)
    private String title;

    @OneToMany(mappedBy = "quiz", fetch = FetchType.EAGER)
    @OrderBy("position ASC")
    private List<QuizQuestion> questions = new ArrayList<>();

    protected Quiz() {}

    public Long getId() { return id; }
    public String getAreaCode() { return areaCode; }
    public String getTitle() { return title; }
    public List<QuizQuestion> getQuestions() { return questions; }
}
