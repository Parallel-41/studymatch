package pt.upt.studymatch.academic.api;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.upt.studymatch.academic.application.AcademicStructureService;

import java.net.URI;
import java.util.List;

/** Programmes, course units and teachers (#175). Reading the course units stays in AcademicHistoryController. */
@RestController
@RequestMapping("/api")
public class AcademicStructureController {

    private final AcademicStructureService service;

    public AcademicStructureController(AcademicStructureService service) {
        this.service = service;
    }

    @GetMapping("/programmes")
    public List<ProgrammeResponse> programmes() {
        return service.programmes().stream().map(ProgrammeResponse::from).toList();
    }

    @PostMapping("/programmes")
    public ResponseEntity<ProgrammeResponse> createProgramme(@Valid @RequestBody ProgrammeRequest request) {
        ProgrammeResponse created = ProgrammeResponse.from(service.createProgramme(request));
        return ResponseEntity.created(location(created.id())).body(created);
    }

    @PutMapping("/programmes/{id}")
    public ProgrammeResponse updateProgramme(@PathVariable Long id, @Valid @RequestBody ProgrammeRequest request) {
        return ProgrammeResponse.from(service.updateProgramme(id, request));
    }

    @PostMapping("/course-units")
    public ResponseEntity<CourseUnitResponse> createCourseUnit(@Valid @RequestBody CourseUnitRequest request) {
        CourseUnitResponse created = CourseUnitResponse.from(service.createCourseUnit(request));
        return ResponseEntity.created(location(created.id())).body(created);
    }

    @PutMapping("/course-units/{id}")
    public CourseUnitResponse updateCourseUnit(@PathVariable Long id, @Valid @RequestBody CourseUnitRequest request) {
        return CourseUnitResponse.from(service.updateCourseUnit(id, request));
    }

    @GetMapping("/teachers")
    public List<TeacherResponse> teachers() {
        return service.teachers().stream().map(TeacherResponse::from).toList();
    }

    private static URI location(Long id) {
        return ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(id).toUri();
    }
}
