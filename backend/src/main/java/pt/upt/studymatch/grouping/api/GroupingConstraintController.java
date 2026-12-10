package pt.upt.studymatch.grouping.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.upt.studymatch.auth.api.CurrentUser;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.grouping.application.GroupingConstraintService;
import pt.upt.studymatch.grouping.domain.GroupingConstraint;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/grouping-contexts/{contextId}/constraints")
public class GroupingConstraintController {

    private final GroupingConstraintService constraintService;

    public GroupingConstraintController(GroupingConstraintService constraintService) {
        this.constraintService = constraintService;
    }

    @GetMapping
    public List<GroupingConstraintResponse> findAll(
        @PathVariable Long contextId,
        HttpServletRequest httpRequest
    ) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        List<GroupingConstraint> constraints = actor == null
            ? constraintService.findAllByContext(contextId)
            : constraintService.findAllByContext(contextId, actor);
        return constraints.stream()
            .map(GroupingConstraintResponse::from)
            .toList();
    }

    @PostMapping
    public ResponseEntity<GroupingConstraintResponse> create(
        @PathVariable Long contextId,
        @Valid @RequestBody GroupingConstraintRequest request,
        HttpServletRequest httpRequest
    ) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        GroupingConstraint saved = actor == null
            ? constraintService.add(contextId, request.type(), request.studentIds())
            : constraintService.add(contextId, request.type(), request.studentIds(), actor);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{constraintId}")
            .buildAndExpand(saved.getId())
            .toUri();
        return ResponseEntity.created(location).body(GroupingConstraintResponse.from(saved));
    }

    @DeleteMapping("/{constraintId}")
    public ResponseEntity<Void> delete(
        @PathVariable Long contextId,
        @PathVariable Long constraintId,
        HttpServletRequest httpRequest
    ) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        if (actor == null) {
            constraintService.delete(contextId, constraintId);
        } else {
            constraintService.delete(contextId, constraintId, actor);
        }
        return ResponseEntity.noContent().build();
    }
}
