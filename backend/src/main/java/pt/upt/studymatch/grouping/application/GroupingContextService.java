package pt.upt.studymatch.grouping.application;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.academic.domain.CourseUnit;
import pt.upt.studymatch.academic.domain.Enrolment;
import pt.upt.studymatch.academic.infrastructure.CourseUnitRepository;
import pt.upt.studymatch.academic.infrastructure.EnrolmentRepository;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.auth.domain.UserAccount;
import pt.upt.studymatch.auth.infrastructure.UserAccountRepository;
import pt.upt.studymatch.grouping.domain.GroupingConstraint;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.infrastructure.GroupingConstraintRepository;
import pt.upt.studymatch.grouping.infrastructure.GroupingContextRepository;
import pt.upt.studymatch.profile.application.ProfileService;
import pt.upt.studymatch.profile.domain.StudentProfile;
import pt.upt.studymatch.student.application.StudentNotFoundException;
import pt.upt.studymatch.student.domain.Student;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.time.Clock;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class GroupingContextService {

    static final String DEFAULT_DEMO_TEACHER_EMAIL = "teacher1@upt.pt";

    private final GroupingContextRepository contextRepository;
    private final StudentRepository studentRepository;
    private final GroupingConstraintRepository constraintRepository;
    private final CourseUnitRepository courseUnitRepository;
    private final EnrolmentRepository enrolmentRepository;
    private final ProfileService profileService;
    private final UserAccountRepository userAccountRepository;
    private final Clock clock;

    public GroupingContextService(
        GroupingContextRepository contextRepository,
        StudentRepository studentRepository,
        GroupingConstraintRepository constraintRepository,
        Clock clock
    ) {
        this(contextRepository, studentRepository, constraintRepository, null, null, null, null, clock);
    }

    @Autowired
    public GroupingContextService(
        GroupingContextRepository contextRepository,
        StudentRepository studentRepository,
        GroupingConstraintRepository constraintRepository,
        CourseUnitRepository courseUnitRepository,
        EnrolmentRepository enrolmentRepository,
        ProfileService profileService,
        UserAccountRepository userAccountRepository,
        Clock clock
    ) {
        this.contextRepository = contextRepository;
        this.studentRepository = studentRepository;
        this.constraintRepository = constraintRepository;
        this.courseUnitRepository = courseUnitRepository;
        this.enrolmentRepository = enrolmentRepository;
        this.profileService = profileService;
        this.userAccountRepository = userAccountRepository;
        this.clock = clock;
    }

    @Transactional
    public GroupingContext create(String name, String description) {
        return create(name, description, null, null);
    }

    @Transactional
    public GroupingContext create(String name, String description, Long courseUnitId, AuthenticatedUser actor) {
        requireTeacherOrAdmin(actor);
        CourseUnit courseUnit = null;
        if (courseUnitId != null && courseUnitRepository != null) {
            courseUnit = courseUnitRepository.findById(courseUnitId)
                .orElseThrow(() -> new CourseUnitNotFoundException(courseUnitId));
        }
        Long ownerAccountId = resolveOwnerAccountId(actor);
        return contextRepository.save(new GroupingContext(name, description, courseUnit, ownerAccountId, clock));
    }

    public List<GroupingContext> findAll() {
        return findAll(null);
    }

    public List<GroupingContext> findAll(AuthenticatedUser actor) {
        requireTeacherOrAdmin(actor);
        if (actor != null && actor.role() == Role.TEACHER) {
            return contextRepository.findAllByOwnerAccountIdOrderByIdDesc(actor.accountId());
        }
        return contextRepository.findAllByOrderByIdDesc();
    }

    public GroupingContext findById(Long id) {
        return findById(id, null);
    }

    public GroupingContext findById(Long id, AuthenticatedUser actor) {
        requireTeacherOrAdmin(actor);
        GroupingContext context = contextRepository.findWithStudentIdsById(id)
            .orElseThrow(() -> new GroupingContextNotFoundException(id));
        requireOwnedOrAdmin(context, actor);
        return context;
    }

    /** Replaces the eligible students and drops constraints referencing removed participants (ADR-0004, D3). */
    @Transactional
    public GroupingContext replaceParticipants(Long contextId, List<Long> studentIds) {
        return replaceParticipants(contextId, studentIds, null);
    }

    @Transactional
    public GroupingContext replaceParticipants(Long contextId, List<Long> studentIds, AuthenticatedUser actor) {
        GroupingContext context = findById(contextId, actor);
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

    @Transactional
    public GroupingContext markReady(Long contextId, AuthenticatedUser actor) {
        GroupingContext context = findById(contextId, actor);
        context.markReady();
        return context;
    }

    @Transactional
    public GroupingContext reopen(Long contextId, AuthenticatedUser actor) {
        GroupingContext context = findById(contextId, actor);
        context.reopen();
        return context;
    }

    @Transactional
    public GroupingContext publish(Long contextId, AuthenticatedUser actor) {
        GroupingContext context = findById(contextId, actor);
        context.publish();
        return context;
    }

    @Transactional
    public GroupingContext unpublish(Long contextId, AuthenticatedUser actor) {
        GroupingContext context = findById(contextId, actor);
        context.unpublish();
        return context;
    }

    @Transactional
    public GroupingContext close(Long contextId, AuthenticatedUser actor) {
        GroupingContext context = findById(contextId, actor);
        context.close();
        return context;
    }

    /** Returns eligible students for the participant picker (enrolled in the context's course unit, or all). */
    public List<EligibleStudentView> findEligibleStudents(Long contextId, AuthenticatedUser actor) {
        GroupingContext context = findById(contextId, actor);
        Set<Long> selectedIds = Set.copyOf(context.getStudentIds());

        Map<Long, Student> eligibleById = new LinkedHashMap<>();
        if (context.getCourseUnit() != null && enrolmentRepository != null) {
            enrolmentRepository.findAllByCourseUnitId(context.getCourseUnit().getId()).stream()
                .map(Enrolment::getStudent)
                .sorted(Comparator.comparing(Student::getNumber))
                .forEach(student -> eligibleById.putIfAbsent(student.getId(), student));
        } else {
            studentRepository.findAll().stream()
                .sorted(Comparator.comparing(Student::getNumber))
                .forEach(student -> eligibleById.putIfAbsent(student.getId(), student));
        }

        return eligibleById.values().stream()
            .map(student -> new EligibleStudentView(
                student.getId(),
                student.getNumber(),
                student.getName(),
                student.getEmail(),
                isColdStart(student.getId()),
                selectedIds.contains(student.getId())
            ))
            .toList();
    }

    public Map<Long, String> ownerNamesFor(List<GroupingContext> contexts) {
        if (userAccountRepository == null || contexts.isEmpty()) {
            return Map.of();
        }
        Set<Long> ownerIds = contexts.stream()
            .map(GroupingContext::getOwnerAccountId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
        if (ownerIds.isEmpty()) {
            return Map.of();
        }
        return userAccountRepository.findAllById(ownerIds).stream()
            .collect(Collectors.toMap(UserAccount::getId, UserAccount::getDisplayName));
    }

    public String ownerNameFor(GroupingContext context) {
        if (userAccountRepository == null || context.getOwnerAccountId() == null) {
            return null;
        }
        return userAccountRepository.findById(context.getOwnerAccountId())
            .map(UserAccount::getDisplayName)
            .orElse(null);
    }

    private boolean isColdStart(Long studentId) {
        if (profileService == null) {
            return true;
        }
        StudentProfile profile = profileService.calculateFor(studentId);
        return profile.areas().stream()
            .noneMatch(area -> area.level() != null && area.confidence().value() > 0.0);
    }

    private Long resolveOwnerAccountId(AuthenticatedUser actor) {
        if (actor != null) {
            return actor.accountId();
        }
        if (userAccountRepository == null) {
            return null;
        }
        return userAccountRepository.findByEmail(DEFAULT_DEMO_TEACHER_EMAIL)
            .map(UserAccount::getId)
            .orElse(null);
    }

    private static void requireTeacherOrAdmin(AuthenticatedUser actor) {
        if (actor != null && actor.role() == Role.STUDENT) {
            throw new ContextAccessDeniedException("Students cannot manage grouping contexts.");
        }
    }

    private static void requireOwnedOrAdmin(GroupingContext context, AuthenticatedUser actor) {
        if (actor != null && actor.role() == Role.TEACHER && !context.isOwnedBy(actor.accountId())) {
            throw new ContextAccessDeniedException("You do not own this grouping context.");
        }
    }
}
