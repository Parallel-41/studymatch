package pt.upt.studymatch.profile.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import pt.upt.studymatch.profile.domain.Quiz;

public interface QuizRepository extends JpaRepository<Quiz, Long> {}
