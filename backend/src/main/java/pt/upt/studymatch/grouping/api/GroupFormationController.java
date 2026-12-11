package pt.upt.studymatch.grouping.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.upt.studymatch.auth.api.CurrentUser;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.application.AuthenticationRequiredException;
import pt.upt.studymatch.grouping.application.GroupFormationService;
import pt.upt.studymatch.grouping.application.GroupFormationView;

import java.net.URI;

/** Formations of a context (#192): copy a generation, move students, accept (publishes the context). */
@RestController
@RequestMapping("/api/grouping-contexts/{contextId}/formations")
public class GroupFormationController {

    private final GroupFormationService formationService;

    public GroupFormationController(GroupFormationService formationService) {
        this.formationService = formationService;
    }

    @PostMapping
    public ResponseEntity<GroupFormationView> create(@PathVariable Long contextId,
                                                     @Valid @RequestBody FormationRequest request,
                                                     HttpServletRequest httpRequest) {
        GroupFormationView formation = formationService.create(contextId, request.generationId(), actor(httpRequest));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(formation.id())
            .toUri();
        return ResponseEntity.created(location).body(formation);
    }

    @GetMapping("/{formationId}")
    public GroupFormationView find(@PathVariable Long contextId, @PathVariable Long formationId,
                                   HttpServletRequest httpRequest) {
        return formationService.find(contextId, formationId, actor(httpRequest));
    }

    @PostMapping("/{formationId}/moves")
    public GroupFormationView move(@PathVariable Long contextId, @PathVariable Long formationId,
                                   @Valid @RequestBody MoveRequest request, HttpServletRequest httpRequest) {
        return formationService.move(contextId, formationId, request.studentId(), request.toGroup(),
            actor(httpRequest));
    }

    @PostMapping("/{formationId}/accept")
    public GroupFormationView accept(@PathVariable Long contextId, @PathVariable Long formationId,
                                     HttpServletRequest httpRequest) {
        return formationService.accept(contextId, formationId, actor(httpRequest));
    }

    private static AuthenticatedUser actor(HttpServletRequest httpRequest) {
        return CurrentUser.from(httpRequest).orElseThrow(AuthenticationRequiredException::new);
    }
}
