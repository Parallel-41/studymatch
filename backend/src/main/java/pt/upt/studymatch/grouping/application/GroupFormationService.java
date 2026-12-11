package pt.upt.studymatch.grouping.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.grouping.application.GroupGenerationView.GroupAreaView;
import pt.upt.studymatch.grouping.application.GroupGenerationView.GroupView;
import pt.upt.studymatch.grouping.application.GroupGenerationView.MemberAreaView;
import pt.upt.studymatch.grouping.application.GroupGenerationView.MemberView;
import pt.upt.studymatch.grouping.domain.AreaSnapshot;
import pt.upt.studymatch.grouping.domain.ConstraintSet;
import pt.upt.studymatch.grouping.domain.GroupAssignment;
import pt.upt.studymatch.grouping.domain.GroupExplainer;
import pt.upt.studymatch.grouping.domain.GroupExplanation;
import pt.upt.studymatch.grouping.domain.GroupExplanation.MemberExplanation;
import pt.upt.studymatch.grouping.domain.GroupFormation;
import pt.upt.studymatch.grouping.domain.GroupGeneration;
import pt.upt.studymatch.grouping.domain.GroupMember;
import pt.upt.studymatch.grouping.domain.GroupScorer;
import pt.upt.studymatch.grouping.domain.GroupingConstraint;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.domain.GroupingContextStatus;
import pt.upt.studymatch.grouping.domain.MatchedGroup;
import pt.upt.studymatch.grouping.domain.MatchingCandidate;
import pt.upt.studymatch.grouping.domain.MatchingConstraint;
import pt.upt.studymatch.grouping.infrastructure.GroupFormationRepository;
import pt.upt.studymatch.grouping.infrastructure.GroupGenerationRepository;
import pt.upt.studymatch.grouping.infrastructure.GroupingConstraintRepository;
import pt.upt.studymatch.grouping.infrastructure.GroupingContextRepository;
import pt.upt.studymatch.student.application.StudentNotFoundException;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Formations (#192): an editable copy of a generation that the teacher adjusts and accepts. Scores and
 * explanations are recomputed from the generation snapshot with the same scorer and explainer as the matcher.
 */
@Service
@Transactional(readOnly = true)
public class GroupFormationService {

    private final GroupingContextService contextService;
    private final GroupGenerationRepository generationRepository;
    private final GroupFormationRepository formationRepository;
    private final GroupingConstraintRepository constraintRepository;
    private final GroupingContextRepository contextRepository;
    private final StudentRepository studentRepository;
    private final Clock clock;

    public GroupFormationService(GroupingContextService contextService,
                                 GroupGenerationRepository generationRepository,
                                 GroupFormationRepository formationRepository,
                                 GroupingConstraintRepository constraintRepository,
                                 GroupingContextRepository contextRepository,
                                 StudentRepository studentRepository,
                                 Clock clock) {
        this.contextService = contextService;
        this.generationRepository = generationRepository;
        this.formationRepository = formationRepository;
        this.constraintRepository = constraintRepository;
        this.contextRepository = contextRepository;
        this.studentRepository = studentRepository;
        this.clock = clock;
    }

    @Transactional
    public GroupFormationView create(Long contextId, Long generationId, AuthenticatedUser actor) {
        GroupingContext context = contextService.findById(contextId, actor);
        context.ensureCanGenerate();
        GroupGeneration generation = generationRepository.findByIdAndContextId(generationId, contextId)
            .orElseThrow(() -> new GroupGenerationNotFoundException(contextId, generationId));
        GroupFormation formation = formationRepository.save(new GroupFormation(generation, now()));
        return view(formation, generation, context.scorer());
    }

    /**
     * The student's groups: for each published or closed context, the group of the latest accepted formation
     * (a context unpublished and accepted again keeps the older formation accepted too).
     */
    public List<StudentGroupView> studentGroups(Long studentId) {
        if (!studentRepository.existsById(studentId)) {
            throw new StudentNotFoundException(studentId);
        }
        Map<Long, GroupFormation> latest = new LinkedHashMap<>();
        formationRepository.findAcceptedWithStudent(studentId)
            .forEach(formation -> latest.putIfAbsent(formation.getContextId(), formation));
        List<StudentGroupView> groups = new ArrayList<>();
        for (GroupingContext context : contextRepository.findAllById(latest.keySet())) {
            if (context.getStatus() != GroupingContextStatus.PUBLISHED
                && context.getStatus() != GroupingContextStatus.CLOSED) {
                continue;
            }
            GroupFormation formation = latest.get(context.getId());
            view(formation, generationOf(formation), context.scorer()).groups().stream()
                .filter(group -> group.members().stream().anyMatch(member -> member.studentId().equals(studentId)))
                .findFirst()
                .ifPresent(group -> groups.add(new StudentGroupView(context.getId(), context.getName(),
                    context.getStatus(), formation.getId(), formation.getAcceptedAt(), group.number(),
                    group.explanation(), ownExplanation(group, studentId), mates(group))));
        }
        groups.sort(Comparator.comparing(StudentGroupView::acceptedAt).reversed());
        return groups;
    }

    private static String ownExplanation(GroupView group, Long studentId) {
        return group.members().stream()
            .filter(member -> member.studentId().equals(studentId))
            .map(MemberView::explanation)
            .findFirst()
            .orElseThrow();
    }

    private static List<StudentGroupView.Mate> mates(GroupView group) {
        return group.members().stream()
            .map(member -> new StudentGroupView.Mate(member.studentId(), member.number(), member.name()))
            .toList();
    }

    public GroupFormationView find(Long contextId, Long formationId, AuthenticatedUser actor) {
        GroupingContext context = contextService.findById(contextId, actor);
        GroupFormation formation = formation(contextId, formationId);
        return view(formation, generationOf(formation), context.scorer());
    }

    /** Moves a student; 422 when a group would leave 4–5 students or a constraint would break. */
    @Transactional
    public GroupFormationView move(Long contextId, Long formationId, long studentId, int toGroup,
                                   AuthenticatedUser actor) {
        GroupingContext context = contextService.findById(contextId, actor);
        context.ensureCanGenerate();
        GroupFormation formation = formation(contextId, formationId);
        List<Long> students = formation.groups().stream().flatMap(List::stream).toList();
        formation.move(studentId, toGroup, ConstraintSet.of(constraintsOn(contextId, students), students),
            context.getMinGroupSize(), context.getMaxGroupSize());
        return view(formation, generationOf(formation), context.scorer());
    }

    /** Accepts the formation and publishes the context (READY → PUBLISHED). */
    @Transactional
    public GroupFormationView accept(Long contextId, Long formationId, AuthenticatedUser actor) {
        GroupingContext context = contextService.findById(contextId, actor);
        GroupFormation formation = formation(contextId, formationId);
        context.publish();
        formation.accept(now());
        return view(formation, generationOf(formation), context.scorer());
    }

    private GroupFormation formation(Long contextId, Long formationId) {
        return formationRepository.findByIdAndContextId(formationId, contextId)
            .orElseThrow(() -> new GroupFormationNotFoundException(contextId, formationId));
    }

    private GroupGeneration generationOf(GroupFormation formation) {
        return generationRepository.findById(formation.getGenerationId())
            .orElseThrow(() -> new GroupGenerationNotFoundException(formation.getContextId(),
                formation.getGenerationId()));
    }

    private Instant now() {
        // DATETIME(6) keeps microseconds: truncate so the answer equals what a later GET reads.
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    /** The context's constraints about students of the formation; one naming anyone else cannot apply here. */
    private List<MatchingConstraint> constraintsOn(Long contextId, List<Long> students) {
        return constraintRepository.findAllByContextIdOrderByIdAsc(contextId).stream()
            .map(GroupingConstraint::toDomain)
            .filter(constraint -> students.containsAll(constraint.studentIds()))
            .toList();
    }

    GroupFormationView view(GroupFormation formation, GroupGeneration generation, GroupScorer scorer) {
        Map<Long, GroupMember> members = new HashMap<>();
        Map<String, String> areaNames = new LinkedHashMap<>();
        generation.getGroups().forEach(group -> {
            group.getMembers().forEach(member -> members.put(member.getStudentId(), member));
            group.getAreas().forEach(area -> areaNames.putIfAbsent(area.getCode(), area.getName()));
        });
        List<MatchingCandidate> candidates = members.values().stream()
            .map(member -> MatchingCandidate.fromSnapshot(member.getStudentId(), member.getAreas()))
            .toList();
        Map<Long, MatchingCandidate> byId = new HashMap<>();
        candidates.forEach(candidate -> byId.put(candidate.studentId(), candidate));

        List<List<Long>> ids = formation.groups();
        List<List<MatchingCandidate>> groups = ids.stream()
            .map(group -> group.stream().map(byId::get).toList())
            .toList();
        List<MatchedGroup> matched = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            matched.add(new MatchedGroup(i + 1, ids.get(i), scorer.coverage(groups.get(i))));
        }
        double score = scorer.score(groups);
        List<GroupExplanation> explanations = new GroupExplainer(scorer, areaNames).explain(
            new GroupAssignment(matched, score, generation.getSeed(), Optional.empty()), candidates,
            constraintsOn(formation.getContextId(), List.copyOf(members.keySet())));

        List<GroupView> views = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            views.add(group(explanations.get(i), members, areaNames));
        }
        return new GroupFormationView(formation.getId(), formation.getContextId(), formation.getGenerationId(),
            formation.getCreatedAt(), formation.getAcceptedAt(), GroupScorer.round(score), views);
    }

    private static GroupView group(GroupExplanation explanation, Map<Long, GroupMember> members,
                                   Map<String, String> areaNames) {
        List<GroupAreaView> areas = explanation.areas().stream()
            .map(area -> new GroupAreaView(area.areaCode(), areaNames.getOrDefault(area.areaCode(), area.areaCode()),
                area.level() == null ? null : GroupScorer.round(area.level())))
            .toList();
        List<MemberView> memberViews = explanation.members().stream()
            .map(text -> member(members.get(text.studentId()), text))
            .toList();
        return new GroupView(null, explanation.number(), GroupScorer.round(explanation.score()), areas,
            explanation.text(), memberViews);
    }

    private static MemberView member(GroupMember member, MemberExplanation explanation) {
        List<MemberAreaView> areas = member.getAreas().stream()
            .map(GroupFormationService::area)
            .toList();
        return new MemberView(member.getStudentId(), member.getStudentNumber(), member.getStudentName(), areas,
            explanation.text());
    }

    private static MemberAreaView area(AreaSnapshot area) {
        return new MemberAreaView(area.getCode(), area.getName(), area.getLevel(), area.getConfidence());
    }
}
