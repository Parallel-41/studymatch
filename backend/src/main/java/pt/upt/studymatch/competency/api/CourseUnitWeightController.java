package pt.upt.studymatch.competency.api;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.upt.studymatch.competency.application.CourseUnitWeightService;

import java.util.List;

@RestController
@RequestMapping("/api/course-units/{id}/competencies")
public class CourseUnitWeightController {

    private final CourseUnitWeightService service;

    public CourseUnitWeightController(CourseUnitWeightService service) {
        this.service = service;
    }

    @GetMapping
    public List<UnitWeightResponse> weights(@PathVariable Long id) {
        return service.weightsOf(id);
    }

    @PutMapping
    public List<UnitWeightResponse> replace(@PathVariable Long id, @Valid @RequestBody UnitWeightRequest request) {
        return service.replace(id, request);
    }
}
