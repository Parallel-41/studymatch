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
import pt.upt.studymatch.auth.application.AuthenticationRequiredException;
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
        AuthenticatedUser actor = requireActor(httpRequest);
        GroupingContext saved = contextService.create(
            request.name(), request.description(), request.courseUnitId(), actor
        );
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(saved.getId())
            .toUri();
        return ResponseEntity.created(location).body(toResponse(saved));
    }

    @GetMapping
    public List<GroupingContextResponse> findAll(HttpServletRequest httpRequest) {
        AuthenticatedUser actor = requireActor(httpRequest);
        List<GroupingContext> contexts = contextService.findAll(actor);
        Map<Long, String> ownerNames = contextService.ownerNamesFor(contexts);
        return contexts.stream()
            .map(ctx -> GroupingContextResponse.from(ctx, ownerNames.get(ctx.getOwnerAccountId())))
            .toList();
    }

    @GetMapping("/{id}")
    public GroupingContextResponse findById(@PathVariable Long id, HttpServletRequest httpRequest) {
        return toResponse(contextService.findById(id, requireActor(httpRequest)));
    }

    @PutMapping("/{id}/participants")
    public GroupingContextResponse replaceParticipants(
        @PathVariable Long id,
        @Valid @RequestBody ParticipantsRequest request,
        HttpServletRequest httpRequest
    ) {
        return toResponse(contextService.replaceParticipants(id, request.studentIds(), requireActor(httpRequest)));
    }

    @GetMapping("/{id}/settings")
    public ContextSettingsRequest settings(@PathVariable Long id, HttpServletRequest httpRequest) {
        return settingsOf(contextService.findById(id, requireActor(httpRequest)));
    }

    @PutMapping("/{id}/settings")
    public ContextSettingsRequest changeSettings(
        @PathVariable Long id,
        @Valid @RequestBody ContextSettingsRequest request,
        HttpServletRequest httpRequest
    ) {
        return settingsOf(contextService.changeSettings(id, request.minGroupSize(), request.maxGroupSize(),
            request.coverageWeight(), request.balanceWeight(), requireActor(httpRequest)));
    }

    private static ContextSettingsRequest settingsOf(GroupingContext context) {
        return new ContextSettingsRequest(context.getMinGroupSize(), context.getMaxGroupSize(),
            context.getCoverageWeight(), context.getBalanceWeight());
    }

    @GetMapping("/{id}/eligible-students")
    public List<EligibleStudentResponse> eligibleStudents(
        @PathVariable Long id,
        HttpServletRequest httpRequest
    ) {
        return contextService.findEligibleStudents(id, requireActor(httpRequest)).stream()
            .map(EligibleStudentResponse::from)
            .toList();
    }

    @PostMapping("/{id}/ready")
    public GroupingContextResponse markReady(@PathVariable Long id, HttpServletRequest httpRequest) {
        return toResponse(contextService.markReady(id, requireActor(httpRequest)));
    }

    @PostMapping("/{id}/reopen")
    public GroupingContextResponse reopen(@PathVariable Long id, HttpServletRequest httpRequest) {
        return toResponse(contextService.reopen(id, requireActor(httpRequest)));
    }

    @PostMapping("/{id}/unpublish")
    public GroupingContextResponse unpublish(@PathVariable Long id, HttpServletRequest httpRequest) {
        return toResponse(contextService.unpublish(id, requireActor(httpRequest)));
    }

    @PostMapping("/{id}/close")
    public GroupingContextResponse close(@PathVariable Long id, HttpServletRequest httpRequest) {
        return toResponse(contextService.close(id, requireActor(httpRequest)));
    }

    private static AuthenticatedUser requireActor(HttpServletRequest httpRequest) {
        return CurrentUser.from(httpRequest).orElseThrow(AuthenticationRequiredException::new);
    }

    private GroupingContextResponse toResponse(GroupingContext context) {
        return GroupingContextResponse.from(context, contextService.ownerNameFor(context));
    }
}
