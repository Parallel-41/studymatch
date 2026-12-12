package pt.upt.studymatch.profile.domain;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "quiz_question")
public class QuizQuestion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @Column(nullable = false)
    private String prompt;

    @Column(nullable = false)
    private int position;

    @OneToMany(mappedBy = "question", fetch = FetchType.EAGER)
    @OrderBy("position ASC")
    private List<QuizOption> options = new ArrayList<>();

    protected QuizQuestion() {}

    public Long getId() { return id; }
    public String getPrompt() { return prompt; }
    public List<QuizOption> getOptions() { return options; }
}
