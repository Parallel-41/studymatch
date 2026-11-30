package pt.upt.studymatch.grouping.api;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.upt.studymatch.grouping.application.GroupGenerationService;
import pt.upt.studymatch.grouping.application.GroupGenerationView;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/grouping-contexts/{contextId}/generations")
public class GroupGenerationController {

    private final GroupGenerationService generationService;

    public GroupGenerationController(GroupGenerationService generationService) {
        this.generationService = generationService;
    }

    @PostMapping
    public ResponseEntity<GroupGenerationView> generate(
        @PathVariable Long contextId,
        @Valid @RequestBody(required = false) GenerationRequest request
    ) {
        GroupGenerationView generation = generationService.generate(
            contextId, request == null ? null : request.seed()
        );
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(generation.id())
            .toUri();
        return ResponseEntity.created(location).body(generation);
    }

    @GetMapping
    public List<GroupGenerationView.Summary> history(@PathVariable Long contextId) {
        return generationService.history(contextId);
    }

    @GetMapping("/{generationId}")
    public GroupGenerationView find(@PathVariable Long contextId, @PathVariable Long generationId) {
        return generationService.find(contextId, generationId);
    }
}
