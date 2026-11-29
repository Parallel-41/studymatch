package pt.upt.studymatch.grouping.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.infrastructure.GroupingContextRepository;
import pt.upt.studymatch.student.application.StudentNotFoundException;
import pt.upt.studymatch.student.domain.Student;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class GroupingContextService {

    private final GroupingContextRepository contextRepository;
    private final StudentRepository studentRepository;
    private final Clock clock;

    public GroupingContextService(
        GroupingContextRepository contextRepository,
        StudentRepository studentRepository,
        Clock clock
    ) {
        this.contextRepository = contextRepository;
        this.studentRepository = studentRepository;
        this.clock = clock;
    }

    @Transactional
    public GroupingContext create(String name, String description) {
        return contextRepository.save(new GroupingContext(name, description, null, clock));
    }

    public List<GroupingContext> findAll() {
        return contextRepository.findAllByOrderByIdDesc();
    }

    public GroupingContext findById(Long id) {
        return contextRepository.findWithStudentIdsById(id)
            .orElseThrow(() -> new GroupingContextNotFoundException(id));
    }

    /** Replaces the eligible students: duplicates give 400 (domain), unknown students give 404. */
    @Transactional
    public GroupingContext replaceParticipants(Long contextId, List<Long> studentIds) {
        GroupingContext context = findById(contextId);
        context.replaceParticipants(studentIds);

        Set<Long> existing = studentRepository.findAllById(studentIds).stream()
            .map(Student::getId)
            .collect(Collectors.toSet());
        studentIds.stream()
            .filter(id -> !existing.contains(id))
            .findFirst()
            .ifPresent(id -> {
                throw new StudentNotFoundException(id);
            });

        return context;
    }
}
