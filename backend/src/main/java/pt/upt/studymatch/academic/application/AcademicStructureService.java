package pt.upt.studymatch.academic.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.academic.api.CourseUnitRequest;
import pt.upt.studymatch.academic.api.ProgrammeRequest;
import pt.upt.studymatch.academic.domain.CourseUnit;
import pt.upt.studymatch.academic.domain.DegreeProgram;
import pt.upt.studymatch.academic.domain.Teacher;
import pt.upt.studymatch.academic.infrastructure.CourseUnitRepository;
import pt.upt.studymatch.academic.infrastructure.DegreeProgramRepository;
import pt.upt.studymatch.academic.infrastructure.TeacherRepository;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Programmes, course units and teachers, managed by the admin (#175). A duplicate code or e-mail is refused
 * by the unique constraints of V3/V14 and answered with 409.
 */
@Service
@Transactional
public class AcademicStructureService {

    private final DegreeProgramRepository programmeRepository;
    private final CourseUnitRepository courseUnitRepository;
    private final TeacherRepository teacherRepository;

    public AcademicStructureService(DegreeProgramRepository programmeRepository,
                                    CourseUnitRepository courseUnitRepository,
                                    TeacherRepository teacherRepository) {
        this.programmeRepository = programmeRepository;
        this.courseUnitRepository = courseUnitRepository;
        this.teacherRepository = teacherRepository;
    }

    @Transactional(readOnly = true)
    public List<DegreeProgram> programmes() {
        return programmeRepository.findAll().stream()
            .sorted(Comparator.comparing(DegreeProgram::getCode))
            .toList();
    }

    public DegreeProgram createProgramme(ProgrammeRequest request) {
        return programmeRepository.saveAndFlush(new DegreeProgram(request.code().trim(), request.name().trim()));
    }

    public DegreeProgram updateProgramme(Long id, ProgrammeRequest request) {
        DegreeProgram programme = programmeRepository.findById(id)
            .orElseThrow(() -> new ProgrammeNotFoundException(id));
        programme.update(request.code().trim(), request.name().trim());
        return programmeRepository.saveAndFlush(programme);
    }

    public CourseUnit createCourseUnit(CourseUnitRequest request) {
        CourseUnit unit = new CourseUnit(request.code().trim(), request.name().trim(), request.curricularYear(),
            request.semester(), request.ects(), programmeFor(request));
        unit.assignTeachers(teachersFor(request));
        return courseUnitRepository.saveAndFlush(unit);
    }

    public CourseUnit updateCourseUnit(Long id, CourseUnitRequest request) {
        CourseUnit unit = courseUnitRepository.findById(id)
            .orElseThrow(() -> new CourseUnitNotFoundException(id));
        unit.update(request.code().trim(), request.name().trim(), request.curricularYear(), request.semester(),
            request.ects(), programmeFor(request), teachersFor(request));
        return courseUnitRepository.saveAndFlush(unit);
    }

    @Transactional(readOnly = true)
    public List<Teacher> teachers() {
        return teacherRepository.findAllByOrderByNameAscIdAsc();
    }

    /** The programme is part of the body, so an unknown id is invalid data (400), not a missing resource. */
    private DegreeProgram programmeFor(CourseUnitRequest request) {
        return programmeRepository.findById(request.programmeId())
            .orElseThrow(() -> new IllegalArgumentException("Unknown programme: " + request.programmeId()));
    }

    private Set<Teacher> teachersFor(CourseUnitRequest request) {
        if (request.teacherIds() == null || request.teacherIds().isEmpty()) {
            return Set.of();
        }
        Set<Long> ids = new HashSet<>(request.teacherIds());
        List<Teacher> found = teacherRepository.findAllById(ids);
        if (found.size() != ids.size()) {
            Set<Long> missing = new HashSet<>(ids);
            found.forEach(teacher -> missing.remove(teacher.getId()));
            throw new IllegalArgumentException("Unknown teachers: " + missing.stream().sorted().toList());
        }
        return new HashSet<>(found);
    }
}
