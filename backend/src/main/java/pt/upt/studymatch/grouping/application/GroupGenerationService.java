package pt.upt.studymatch.grouping.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.competency.domain.CompetencyArea;
import pt.upt.studymatch.competency.infrastructure.CompetencyAreaRepository;
import pt.upt.studymatch.grouping.domain.AreaSnapshot;
import pt.upt.studymatch.grouping.domain.GroupAssignment;
import pt.upt.studymatch.grouping.domain.GroupExplainer;
import pt.upt.studymatch.grouping.domain.GroupExplanation;
import pt.upt.studymatch.grouping.domain.GroupExplanation.MemberExplanation;
import pt.upt.studymatch.grouping.domain.GroupGeneration;
import pt.upt.studymatch.grouping.domain.GroupMatcher;
import pt.upt.studymatch.grouping.domain.GroupMember;
import pt.upt.studymatch.grouping.domain.GroupScorer;
import pt.upt.studymatch.grouping.domain.GroupingConstraint;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.domain.MatchedGroup;
import pt.upt.studymatch.grouping.domain.MatchingCandidate;
import pt.upt.studymatch.grouping.domain.MatchingConstraint;
import pt.upt.studymatch.grouping.domain.StudentGroup;
import pt.upt.studymatch.grouping.domain.UnsatisfiableConstraintsException;
import pt.upt.studymatch.grouping.infrastructure.GroupingConstraintRepository;
import pt.upt.studymatch.grouping.infrastructure.GroupGenerationRepository;
import pt.upt.studymatch.profile.application.ProfileService;
import pt.upt.studymatch.profile.domain.StudentProfile;
import pt.upt.studymatch.student.domain.Student;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Runs the matcher for a context and persists the result with a snapshot of the levels and
 * explanations used (ADR-0004, #110). Views are built inside the transaction (open-in-view is off).
 */
@Service
@Transactional(readOnly = true)
public class GroupGenerationService {

    private final GroupingContextService contextService;
    private final StudentRepository studentRepository;
    private final ProfileService profileService;
    private final CompetencyAreaRepository areaRepository;
    private final GroupGenerationRepository generationRepository;
    private final GroupingConstraintRepository constraintRepository;
    private final Clock clock;
    private final GroupScorer scorer = new GroupScorer();

    public GroupGenerationService(GroupingContextService contextService,
                                  StudentRepository studentRepository,
                                  ProfileService profileService,
                                  CompetencyAreaRepository areaRepository,
                                  GroupGenerationRepository generationRepository,
                                  GroupingConstraintRepository constraintRepository,
                                  Clock clock) {
        this.contextService = contextService;
        this.studentRepository = studentRepository;
        this.profileService = profileService;
        this.areaRepository = areaRepository;
        this.generationRepository = generationRepository;
        this.constraintRepository = constraintRepository;
        this.clock = clock;
    }

    /**
     * Generates and saves groups; too few students or impossible rules throw before anything is saved (422).
     *
     * @param requestedSeed seed to reproduce a previous result, or {@code null} for a new random one
     */
    @Transactional
    public GroupGenerationView generate(Long contextId, Long requestedSeed) {
        return generate(contextId, requestedSeed, null);
    }

    @Transactional
    public GroupGenerationView generate(Long contextId, Long requestedSeed, AuthenticatedUser actor) {
        GroupingContext context = actor == null ? contextService.findById(contextId) : contextService.findById(contextId, actor);
        context.ensureCanGenerate();
        List<Long> studentIds = context.getStudentIds();

        Map<Long, Student> students = studentRepository.findAllById(studentIds).stream()
            .collect(Collectors.toMap(Student::getId, Function.identity()));
        // shortcut: one profile computation per student (a few queries each); batch them in #127 if JMeter shows it matters
        Map<Long, StudentProfile> profiles = new HashMap<>();
        studentIds.forEach(id -> profiles.put(id, profileService.calculateFor(id)));

        List<MatchingCandidate> candidates = studentIds.stream()
            .map(id -> MatchingCandidate.fromProfile(id, profiles.get(id)))
            .toList();
        // Seeds stay below 2^31 so the frontend (JavaScript numbers) can send them back unchanged.
        long seed = requestedSeed != null ? requestedSeed : ThreadLocalRandom.current().nextInt(Integer.MAX_VALUE);
        List<MatchingConstraint> constraints = constraintsFor(contextId, studentIds);
        GroupAssignment assignment = new GroupMatcher().match(candidates, constraints, seed);

        Map<String, String> areaNames = areaNames();
        List<GroupExplanation> explanations =
            new GroupExplainer(scorer, areaNames).explain(assignment, candidates, constraints);

        List<StudentGroup> groups = new ArrayList<>();
        for (int i = 0; i < assignment.groups().size(); i++) {
            groups.add(group(assignment.groups().get(i), explanations.get(i), students, profiles, areaNames));
        }
        // DATETIME(6) keeps microseconds: truncate so the POST answer equals what a later GET reads.
        GroupGeneration generation = new GroupGeneration(contextId, clock.instant().truncatedTo(ChronoUnit.MICROS), seed,
            GroupScorer.round(assignment.score()), assignment.warning().orElse(null), groups);
        return GroupGenerationView.from(generationRepository.save(generation));
    }

    /** History of a context, newest first. */
    public List<GroupGenerationView.Summary> history(Long contextId) {
        return history(contextId, null);
    }

    public List<GroupGenerationView.Summary> history(Long contextId, AuthenticatedUser actor) {
        if (actor == null) { contextService.findById(contextId); } else { contextService.findById(contextId, actor); }
        return generationRepository.findByContextIdOrderByGeneratedAtDescIdDesc(contextId).stream()
            .map(GroupGenerationView.Summary::from)
            .toList();
    }

    public GroupGenerationView find(Long contextId, Long generationId) {
        return find(contextId, generationId, null);
    }

    public GroupGenerationView find(Long contextId, Long generationId, AuthenticatedUser actor) {
        if (actor != null) {
            if (actor == null) { contextService.findById(contextId); } else { contextService.findById(contextId, actor); }
        }
        return generationRepository.findByIdAndContextId(generationId, contextId)
            .map(GroupGenerationView::from)
            .orElseThrow(() -> new GroupGenerationNotFoundException(contextId, generationId));
    }

    /** A constraint naming a student who is no longer a participant cannot be applied: 422, nothing saved. */
    private List<MatchingConstraint> constraintsFor(Long contextId, List<Long> participantIds) {
        List<MatchingConstraint> constraints = constraintRepository.findAllByContextIdOrderByIdAsc(contextId).stream()
            .map(GroupingConstraint::toDomain)
            .toList();
        for (MatchingConstraint constraint : constraints) {
            for (Long id : constraint.studentIds()) {
                if (!participantIds.contains(id)) {
                    throw new UnsatisfiableConstraintsException("Student " + id + " in a " + constraint.type()
                        + " constraint is not a participant; delete or edit that constraint");
                }
            }
        }
        return constraints;
    }

    private StudentGroup group(MatchedGroup matched, GroupExplanation explanation, Map<Long, Student> students,
                               Map<Long, StudentProfile> profiles, Map<String, String> areaNames) {
        List<AreaSnapshot> areas = explanation.areas().stream()
            .map(area -> new AreaSnapshot(area.areaCode(), areaNames.getOrDefault(area.areaCode(), area.areaCode()),
                area.level() == null ? null : GroupScorer.round(area.level()), null))
            .toList();
        Map<Long, String> memberTexts = explanation.members().stream()
            .collect(Collectors.toMap(MemberExplanation::studentId, MemberExplanation::text));

        List<GroupMember> members = matched.studentIds().stream()
            .map(id -> member(students.get(id), profiles.get(id), memberTexts.get(id), areaNames))
            .toList();
        return new StudentGroup(matched.number(), GroupScorer.round(explanation.score()), explanation.text(),
            areas, members);
    }

    private static GroupMember member(Student student, StudentProfile profile, String explanation,
                                      Map<String, String> areaNames) {
        List<AreaSnapshot> areas = profile.areas().stream()
            .map(area -> new AreaSnapshot(area.areaCode(), areaNames.getOrDefault(area.areaCode(), area.areaCode()),
                area.hasData() ? GroupScorer.round(area.level().value()) : null,
                Math.round(area.confidence().value() * 100) / 100.0))
            .toList();
        return new GroupMember(student.getId(), student.getNumber(), student.getName(), explanation, areas);
    }

    private Map<String, String> areaNames() {
        return areaRepository.findAllByOrderByIdAsc().stream()
            .collect(Collectors.toMap(CompetencyArea::getCode, CompetencyArea::getName, (a, b) -> a,
                LinkedHashMap::new));
    }
}
