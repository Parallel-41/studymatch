package pt.upt.studymatch.academic.application;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.academic.api.CreateEnrolmentRequest;
import pt.upt.studymatch.academic.api.EnrolmentAttemptRequest;
import pt.upt.studymatch.academic.api.TrajectoryResponse;
import pt.upt.studymatch.academic.domain.Attempt;
import pt.upt.studymatch.academic.domain.CourseUnit;
import pt.upt.studymatch.academic.domain.Enrolment;
import pt.upt.studymatch.academic.domain.EnrolmentStatus;
import pt.upt.studymatch.academic.domain.EvidenceGrade;
import pt.upt.studymatch.academic.infrastructure.CourseUnitRepository;
import pt.upt.studymatch.academic.infrastructure.EnrolmentRepository;
import pt.upt.studymatch.common.domain.Grade;
import pt.upt.studymatch.student.application.StudentNotFoundException;
import pt.upt.studymatch.student.domain.Student;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class TrajectoryApiService {

    public record EnrolmentCreationResult(TrajectoryResponse.EnrolmentView enrolment, boolean created) {}

    private final StudentRepository studentRepository;
    private final CourseUnitRepository courseUnitRepository;
    private final EnrolmentRepository enrolmentRepository;
    private final AcademicHistoryService academicHistoryService;
    private final Clock clock;

    public TrajectoryApiService(
        StudentRepository studentRepository,
        CourseUnitRepository courseUnitRepository,
        EnrolmentRepository enrolmentRepository,
        AcademicHistoryService academicHistoryService,
        Clock clock
    ) {
        this.studentRepository = studentRepository;
        this.courseUnitRepository = courseUnitRepository;
        this.enrolmentRepository = enrolmentRepository;
        this.academicHistoryService = academicHistoryService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TrajectoryResponse trajectory(Long studentId) {
        requireStudent(studentId);
        List<Enrolment> enrolments = enrolmentRepository.findAllByStudentId(studentId);

        Map<String, Map<Integer, List<TrajectoryResponse.EnrolmentView>>> grouped =
            new TreeMap<>(Comparator.reverseOrder());
        int inProgress = 0;

        for (Enrolment enrolment : enrolments) {
            if (enrolment.getStatus() == EnrolmentStatus.ENROLLED) {
                inProgress++;
            }
            TrajectoryResponse.EnrolmentView view = toEnrolmentView(enrolment);
            grouped.computeIfAbsent(enrolment.getAcademicYear(), ignored -> new TreeMap<>())
                .computeIfAbsent(view.semester(), ignored -> new ArrayList<>())
                .add(view);
        }

        List<EvidenceGrade> evidence = academicHistoryService.evidenceGradesFor(studentId);
        int completedEcts = evidence.stream().mapToInt(EvidenceGrade::ects).sum();
        Double weightedAverage = null;
        if (completedEcts > 0) {
            double weightedSum = evidence.stream()
                .mapToDouble(e -> e.grade().value() * e.ects())
                .sum();
            weightedAverage = Math.round((weightedSum / completedEcts) * 100.0) / 100.0;
        }

        List<TrajectoryResponse.Year> years = grouped.entrySet().stream()
            .map(yearEntry -> new TrajectoryResponse.Year(
                yearEntry.getKey(),
                yearEntry.getValue().entrySet().stream()
                    .map(semEntry -> new TrajectoryResponse.Semester(
                        semEntry.getKey(),
                        semEntry.getValue().stream()
                            .sorted(Comparator.comparing(TrajectoryResponse.EnrolmentView::courseUnitCode))
                            .toList()
                    ))
                    .toList()
            ))
            .toList();

        TrajectoryResponse.Summary summary = new TrajectoryResponse.Summary(
            completedEcts,
            weightedAverage,
            evidence.size(),
            inProgress
        );
        return new TrajectoryResponse(summary, years);
    }

    @Transactional
    public EnrolmentCreationResult createEnrolment(Long studentId, CreateEnrolmentRequest request) {
        Student student = requireStudent(studentId);
        CourseUnit unit = courseUnitRepository.findByCode(request.courseUnitCode())
            .orElseThrow(() -> new IllegalArgumentException("Unknown course unit: " + request.courseUnitCode()));
        validateAcademicYear(request.academicYear());

        return enrolmentRepository
            .findByStudentIdAndCourseUnitIdAndAcademicYear(studentId, unit.getId(), request.academicYear())
            .map(existing -> new EnrolmentCreationResult(toEnrolmentView(existing), false))
            .orElseGet(() -> {
                Enrolment created = enrolmentRepository.save(
                    new Enrolment(student, unit, request.academicYear(), EnrolmentStatus.ENROLLED)
                );
                return new EnrolmentCreationResult(toEnrolmentView(created), true);
            });
    }

    @Transactional
    public void deleteEnrolment(Long enrolmentId) {
        Enrolment enrolment = requireEnrolment(enrolmentId);
        enrolmentRepository.delete(enrolment);
    }

    @Transactional
    public TrajectoryResponse.EnrolmentView withdrawEnrolment(Long enrolmentId) {
        Enrolment enrolment = requireEnrolment(enrolmentId);
        enrolment.withdraw(Instant.now(clock));
        return toEnrolmentView(enrolmentRepository.save(enrolment));
    }

    @Transactional
    public TrajectoryResponse.AttemptView addAttempt(Long enrolmentId, EnrolmentAttemptRequest request) {
        Enrolment enrolment = requireEnrolment(enrolmentId);
        LocalDate date = resolveAndValidateDate(request.date());
        boolean duplicateSeason = enrolment.getAttempts().stream()
            .anyMatch(a -> a.getSeason() == request.season());
        if (duplicateSeason) {
            throw new DataIntegrityViolationException("An attempt for this season already exists.");
        }

        Grade grade = request.grade() == null ? null : new Grade(request.grade());
        Attempt attempt = new Attempt(enrolment, request.season(), grade, date);
        enrolment.addAttempt(attempt);
        Enrolment saved = enrolmentRepository.save(enrolment);

        Attempt persisted = saved.getAttempts().stream()
            .filter(a -> a.getSeason() == request.season())
            .findFirst()
            .orElse(attempt);
        return toAttemptView(persisted);
    }

    @Transactional
    public TrajectoryResponse.AttemptView updateAttempt(
        Long enrolmentId,
        Long attemptId,
        EnrolmentAttemptRequest request
    ) {
        Enrolment enrolment = requireEnrolment(enrolmentId);
        LocalDate date = resolveAndValidateDate(request.date());
        requireAttempt(enrolment, attemptId);
        // The domain refuses it too, but as a 400; another attempt in that season is a conflict, as in addAttempt.
        boolean duplicateSeason = enrolment.getAttempts().stream()
            .anyMatch(a -> !a.getId().equals(attemptId) && a.getSeason() == request.season());
        if (duplicateSeason) {
            throw new DataIntegrityViolationException("An attempt for this season already exists.");
        }
        Grade grade = request.grade() == null ? null : new Grade(request.grade());
        Attempt updated = enrolment.updateAttempt(attemptId, request.season(), grade, date);
        enrolmentRepository.save(enrolment);
        return toAttemptView(updated);
    }

    @Transactional
    public void deleteAttempt(Long enrolmentId, Long attemptId) {
        Enrolment enrolment = requireEnrolment(enrolmentId);
        requireAttempt(enrolment, attemptId);
        enrolment.removeAttempt(attemptId);
        enrolmentRepository.save(enrolment);
    }

    private static void requireAttempt(Enrolment enrolment, Long attemptId) {
        if (enrolment.getAttempts().stream().noneMatch(a -> a.getId().equals(attemptId))) {
            throw new AttemptNotFoundException(attemptId);
        }
    }

    private Student requireStudent(Long studentId) {
        return studentRepository.findById(studentId)
            .orElseThrow(() -> new StudentNotFoundException(studentId));
    }

    private Enrolment requireEnrolment(Long enrolmentId) {
        return enrolmentRepository.findById(enrolmentId)
            .orElseThrow(() -> new EnrolmentNotFoundException(enrolmentId));
    }

    private LocalDate resolveAndValidateDate(LocalDate requestedDate) {
        LocalDate today = LocalDate.now(clock);
        LocalDate effective = requestedDate == null ? today : requestedDate;
        if (effective.isAfter(today)) {
            throw new IllegalArgumentException("Attempt date cannot be in the future.");
        }
        return effective;
    }

    private static void validateAcademicYear(String year) {
        if (year == null || !year.matches("\\d{4}/\\d{2}")) {
            throw new IllegalArgumentException("Academic year must have format YYYY/YY.");
        }
        int start = Integer.parseInt(year.substring(0, 4));
        if (Integer.parseInt(year.substring(5, 7)) != (start + 1) % 100) {
            throw new IllegalArgumentException("Academic year must span consecutive years.");
        }
    }

    private static TrajectoryResponse.EnrolmentView toEnrolmentView(Enrolment enrolment) {
        CourseUnit unit = enrolment.getCourseUnit();
        List<TrajectoryResponse.AttemptView> attempts = enrolment.getAttempts().stream()
            .sorted(Comparator.comparing(Attempt::getDate).thenComparing(a -> a.getSeason().name()))
            .map(TrajectoryApiService::toAttemptView)
            .toList();
        Integer finalGrade = enrolment.bestPassingGrade().map(Grade::value).orElse(null);

        return new TrajectoryResponse.EnrolmentView(
            enrolment.getId(),
            unit.getCode(),
            unit.getName(),
            unit.getCurricularYear(),
            unit.getSemester(),
            unit.getEcts(),
            enrolment.getAcademicYear(),
            enrolment.getStatus().name(),
            enrolment.getWithdrawnAt(),
            finalGrade,
            attempts
        );
    }

    private static TrajectoryResponse.AttemptView toAttemptView(Attempt attempt) {
        return new TrajectoryResponse.AttemptView(
            attempt.getId(),
            attempt.getSeason().name(),
            attempt.getGrade() == null ? null : attempt.getGrade().value(),
            attempt.getDate()
        );
    }
}
