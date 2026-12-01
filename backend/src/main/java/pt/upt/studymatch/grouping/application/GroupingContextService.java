package pt.upt.studymatch.grouping.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.grouping.domain.GroupingConstraint;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.infrastructure.GroupingConstraintRepository;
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
    private final GroupingConstraintRepository constraintRepository;
    private final Clock clock;

    public GroupingContextService(
        GroupingContextRepository contextRepository,
        StudentRepository studentRepository,
        GroupingConstraintRepository constraintRepository,
        Clock clock
    ) {
        this.contextRepository = contextRepository;
        this.studentRepository = studentRepository;
        this.constraintRepository = constraintRepository;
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

    /** Replaces the eligible students and drops constraints referencing removed participants (ADR-0004, D3). */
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

        Set<Long> allowedParticipants = Set.copyOf(studentIds);
        List<GroupingConstraint> orphanedConstraints = constraintRepository
            .findAllByContextIdOrderByIdAsc(contextId).stream()
            .filter(rule -> !allowedParticipants.containsAll(rule.getStudentIds()))
            .toList();
        if (!orphanedConstraints.isEmpty()) {
            constraintRepository.deleteAll(orphanedConstraints);
        }

        return context;
    }
}
