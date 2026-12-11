package pt.upt.studymatch.grouping.application;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.grouping.domain.GroupFormation;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.domain.GroupingContextStatus;
import pt.upt.studymatch.grouping.domain.InvalidContextStateException;
import pt.upt.studymatch.grouping.domain.PeerReview;
import pt.upt.studymatch.grouping.infrastructure.GroupFormationRepository;
import pt.upt.studymatch.grouping.infrastructure.GroupingContextRepository;
import pt.upt.studymatch.grouping.infrastructure.PeerReviewRepository;
import pt.upt.studymatch.student.application.StudentNotFoundException;
import pt.upt.studymatch.student.domain.Student;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Peer review inside groups (#178): while a context is PUBLISHED, each student rates their group mates of the
 * accepted formation once, from 1 to 5. Teachers see only the average per student; the profile is not changed.
 */
@Service
@Transactional(readOnly = true)
public class PeerReviewService {

    private final PeerReviewRepository reviewRepository;
    private final GroupFormationRepository formationRepository;
    private final GroupingContextRepository contextRepository;
    private final GroupingContextService contextService;
    private final StudentRepository studentRepository;
    private final Clock clock;

    public PeerReviewService(PeerReviewRepository reviewRepository, GroupFormationRepository formationRepository,
                             GroupingContextRepository contextRepository, GroupingContextService contextService,
                             StudentRepository studentRepository, Clock clock) {
        this.reviewRepository = reviewRepository;
        this.formationRepository = formationRepository;
        this.contextRepository = contextRepository;
        this.contextService = contextService;
        this.studentRepository = studentRepository;
        this.clock = clock;
    }

    @Transactional
    public PeerReviewView review(Long studentId, Long formationId, Long revieweeId, int score, String comment,
                                 AuthenticatedUser actor) {
        requireTheStudent(studentId, actor);
        GroupFormation formation = formationRepository.findById(formationId)
            .orElseThrow(() -> new GroupFormationNotFoundException(formationId));
        GroupingContext context = contextRepository.findById(formation.getContextId())
            .orElseThrow(() -> new GroupingContextNotFoundException(formation.getContextId()));
        if (context.getStatus() != GroupingContextStatus.PUBLISHED) {
            throw new InvalidContextStateException(
                "Peer reviews are open only while the context is PUBLISHED (current: " + context.getStatus() + ").");
        }
        boolean published = formationRepository
            .findFirstByContextIdAndAcceptedAtIsNotNullOrderByAcceptedAtDescIdDesc(context.getId())
            .map(accepted -> accepted.getId().equals(formationId))
            .orElse(false);
        if (!published) {
            throw new InvalidContextStateException("Only the accepted formation of the context can be reviewed.");
        }
        if (reviewRepository.existsByFormationIdAndReviewerIdAndRevieweeId(formationId, studentId, revieweeId)) {
            throw new DuplicatePeerReviewException();
        }
        PeerReview review = new PeerReview(formation, studentId, revieweeId, score, comment, now());
        try {
            return PeerReviewView.of(reviewRepository.saveAndFlush(review));
        } catch (DataIntegrityViolationException exception) {
            // two requests for the same pair at once: the unique key decides
            throw new DuplicatePeerReviewException();
        }
    }

    public List<PeerReviewView> madeBy(Long studentId, AuthenticatedUser actor) {
        if (actor.role() != Role.ADMIN) {
            requireTheStudent(studentId, actor);
        }
        if (!studentRepository.existsById(studentId)) {
            throw new StudentNotFoundException(studentId);
        }
        return reviewRepository.findAllByReviewerIdOrderByCreatedAtDescIdDesc(studentId).stream()
            .map(PeerReviewView::of)
            .toList();
    }

    /** Below this many reviews the average is not shown: in a small group it would tell who wrote it. */
    public static final int MIN_REVIEWS = 2;

    /** Average and number of reviews per reviewed student, for the owner of the context or an admin. */
    public List<PeerReviewSummaryView> summary(Long contextId, AuthenticatedUser actor) {
        contextService.findById(contextId, actor);
        List<Object[]> rows = reviewRepository.summaryOfContext(contextId);
        Map<Long, Student> students = studentRepository.findAllById(rows.stream().map(row -> (Long) row[0]).toList())
            .stream()
            .collect(Collectors.toMap(Student::getId, Function.identity()));
        return rows.stream()
            .map(row -> {
                Student student = students.get((Long) row[0]);
                long reviews = (Long) row[2];
                Double average = reviews < MIN_REVIEWS ? null : Math.round((Double) row[1] * 100.0) / 100.0;
                return new PeerReviewSummaryView(student.getId(), student.getNumber(), student.getName(), average,
                    reviews);
            })
            .sorted(Comparator.comparing(PeerReviewSummaryView::name))
            .toList();
    }

    /** Only the student writes and reads their own reviews: teachers see the summary, never who wrote what. */
    private static void requireTheStudent(Long studentId, AuthenticatedUser actor) {
        if (actor.studentId() == null || !actor.studentId().equals(studentId)) {
            throw new ContextAccessDeniedException("Only the student can write or read their own peer reviews.");
        }
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
