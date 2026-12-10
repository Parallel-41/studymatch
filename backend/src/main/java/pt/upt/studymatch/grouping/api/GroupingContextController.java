package pt.upt.studymatch.grouping.api;

import jakarta.servlet.http.HttpServletRequest;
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
import pt.upt.studymatch.auth.api.CurrentUser;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.grouping.application.GroupingContextService;
import pt.upt.studymatch.grouping.domain.GroupingContext;

import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/grouping-contexts")
public class GroupingContextController {

    private final GroupingContextService contextService;

    public GroupingContextController(GroupingContextService contextService) {
        this.contextService = contextService;
    }

    @PostMapping
    public ResponseEntity<GroupingContextResponse> create(
        @Valid @RequestBody GroupingContextRequest request,
        HttpServletRequest httpRequest
    ) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        GroupingContext saved = (actor == null && request.courseUnitId() == null)
            ? contextService.create(request.name(), request.description())
            : contextService.create(request.name(), request.description(), request.courseUnitId(), actor);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(saved.getId())
            .toUri();
        return ResponseEntity.created(location).body(toResponse(saved));
    }

    @GetMapping
    public List<GroupingContextResponse> findAll(HttpServletRequest httpRequest) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        List<GroupingContext> contexts = actor == null
            ? contextService.findAll()
            : contextService.findAll(actor);
        Map<Long, String> ownerNames = contextService.ownerNamesFor(contexts);
        return contexts.stream()
            .map(ctx -> GroupingContextResponse.from(ctx, ownerNames.get(ctx.getOwnerAccountId())))
            .toList();
    }

    @GetMapping("/{id}")
    public GroupingContextResponse findById(@PathVariable Long id, HttpServletRequest httpRequest) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        GroupingContext context = actor == null
            ? contextService.findById(id)
            : contextService.findById(id, actor);
        return toResponse(context);
    }

    @PutMapping("/{id}/participants")
    public GroupingContextResponse replaceParticipants(
        @PathVariable Long id,
        @Valid @RequestBody ParticipantsRequest request,
        HttpServletRequest httpRequest
    ) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        GroupingContext updated = actor == null
            ? contextService.replaceParticipants(id, request.studentIds())
            : contextService.replaceParticipants(id, request.studentIds(), actor);
        return toResponse(updated);
    }

    @GetMapping("/{id}/eligible-students")
    public List<EligibleStudentResponse> eligibleStudents(
        @PathVariable Long id,
        HttpServletRequest httpRequest
    ) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        return contextService.findEligibleStudents(id, actor).stream()
            .map(EligibleStudentResponse::from)
            .toList();
    }

    @PostMapping("/{id}/ready")
    public GroupingContextResponse markReady(@PathVariable Long id, HttpServletRequest httpRequest) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        return toResponse(contextService.markReady(id, actor));
    }

    @PostMapping("/{id}/reopen")
    public GroupingContextResponse reopen(@PathVariable Long id, HttpServletRequest httpRequest) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        return toResponse(contextService.reopen(id, actor));
    }

    @PostMapping("/{id}/unpublish")
    public GroupingContextResponse unpublish(@PathVariable Long id, HttpServletRequest httpRequest) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        return toResponse(contextService.unpublish(id, actor));
    }

    @PostMapping("/{id}/close")
    public GroupingContextResponse close(@PathVariable Long id, HttpServletRequest httpRequest) {
        AuthenticatedUser actor = CurrentUser.from(httpRequest).orElse(null);
        return toResponse(contextService.close(id, actor));
    }

    private GroupingContextResponse toResponse(GroupingContext context) {
        return GroupingContextResponse.from(context, contextService.ownerNameFor(context));
    }
}
