package pt.upt.studymatch.grouping.api;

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
import pt.upt.studymatch.grouping.application.GroupingContextService;
import pt.upt.studymatch.grouping.domain.GroupingContext;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/grouping-contexts")
public class GroupingContextController {

    private final GroupingContextService contextService;

    public GroupingContextController(GroupingContextService contextService) {
        this.contextService = contextService;
    }

    @PostMapping
    public ResponseEntity<GroupingContextResponse> create(@Valid @RequestBody GroupingContextRequest request) {
        GroupingContext saved = contextService.create(request.name(), request.description());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(saved.getId())
            .toUri();
        return ResponseEntity.created(location).body(GroupingContextResponse.from(saved));
    }

    @GetMapping
    public List<GroupingContextResponse> findAll() {
        return contextService.findAll().stream().map(GroupingContextResponse::from).toList();
    }

    @GetMapping("/{id}")
    public GroupingContextResponse findById(@PathVariable Long id) {
        return GroupingContextResponse.from(contextService.findById(id));
    }

    @PutMapping("/{id}/participants")
    public GroupingContextResponse replaceParticipants(
        @PathVariable Long id,
        @Valid @RequestBody ParticipantsRequest request
    ) {
        return GroupingContextResponse.from(contextService.replaceParticipants(id, request.studentIds()));
    }
}
