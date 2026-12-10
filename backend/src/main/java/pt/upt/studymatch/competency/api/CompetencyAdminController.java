package pt.upt.studymatch.competency.api;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.upt.studymatch.competency.application.CompetencyAdminService;
import pt.upt.studymatch.competency.domain.CompetencyArea;

import java.util.List;

/** Editing the catalogue (#175). Reading it stays in CompetencyController. */
@RestController
@RequestMapping("/api")
public class CompetencyAdminController {

    private final CompetencyAdminService service;

    public CompetencyAdminController(CompetencyAdminService service) {
        this.service = service;
    }

    @PutMapping("/competency-areas/{id}")
    public CompetencyAreaResponse renameArea(@PathVariable Long id, @Valid @RequestBody CompetencyAreaRequest request) {
        CompetencyArea area = service.renameArea(id, request);
        return new CompetencyAreaResponse(area.getId(), area.getCode(), area.getName(), List.of());
    }

    @PostMapping("/competencies")
    public ResponseEntity<CompetencyResponse> create(@Valid @RequestBody CompetencyRequest request) {
        CompetencyResponse created = CompetencyResponse.from(service.create(request));
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}").buildAndExpand(created.id()).toUri()).body(created);
    }

    @PutMapping("/competencies/{id}")
    public CompetencyResponse update(@PathVariable Long id, @Valid @RequestBody CompetencyRequest request) {
        return CompetencyResponse.from(service.update(id, request));
    }

    @DeleteMapping("/competencies/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
