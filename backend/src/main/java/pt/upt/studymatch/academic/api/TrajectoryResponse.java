package pt.upt.studymatch.academic.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record TrajectoryResponse(Summary summary, List<Year> years) {
    public record Summary(int completedEcts, Double weightedAverage, int passedUnits, int inProgressUnits) {}
    public record Year(String academicYear, List<Semester> semesters) {}
    public record Semester(int semester, List<EnrolmentView> enrolments) {}
    public record EnrolmentView(
        Long id,
        String courseUnitCode,
        String courseUnitName,
        int curricularYear,
        int semester,
        int ects,
        String academicYear,
        String status,
        Instant withdrawnAt,
        Integer finalGrade,
        List<AttemptView> attempts
    ) {}
    public record AttemptView(Long id, String season, Integer grade, LocalDate date) {}
}
