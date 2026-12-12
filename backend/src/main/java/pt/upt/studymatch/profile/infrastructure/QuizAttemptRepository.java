package pt.upt.studymatch.profile.infrastructure;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pt.upt.studymatch.profile.domain.QuizAttempt;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {
    List<QuizAttempt> findAllByStudentIdOrderByAttemptedAtDesc(Long studentId);
}
