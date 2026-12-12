package pt.upt.studymatch.academic.api;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.upt.studymatch.academic.application.TrajectoryApiService;

import java.net.URI;

@RestController
@RequestMapping("/api")
public class TrajectoryController {

    private final TrajectoryApiService service;

    public TrajectoryController(TrajectoryApiService service) {
        this.service = service;
    }

    @GetMapping("/students/{id}/trajectory")
    public TrajectoryResponse trajectory(@PathVariable Long id) {
        return service.trajectory(id);
    }

    @PostMapping("/students/{id}/enrolments")
    public ResponseEntity<TrajectoryResponse.EnrolmentView> createEnrolment(
        @PathVariable Long id,
        @Valid @RequestBody CreateEnrolmentRequest request
    ) {
        TrajectoryApiService.EnrolmentCreationResult result = service.createEnrolment(id, request);
        if (result.created()) {
            return ResponseEntity
                .created(URI.create("/api/enrolments/" + result.enrolment().id()))
                .body(result.enrolment());
        }
        return ResponseEntity.ok(result.enrolment());
    }

    @DeleteMapping("/enrolments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEnrolment(@PathVariable Long id) {
        service.deleteEnrolment(id);
    }

    @PostMapping("/enrolments/{id}/withdraw")
    public TrajectoryResponse.EnrolmentView withdrawEnrolment(@PathVariable Long id) {
        return service.withdrawEnrolment(id);
    }

    @PostMapping("/enrolments/{id}/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    public TrajectoryResponse.AttemptView addAttempt(
        @PathVariable Long id,
        @Valid @RequestBody EnrolmentAttemptRequest request
    ) {
        return service.addAttempt(id, request);
    }

    @PutMapping("/enrolments/{id}/attempts/{attemptId}")
    public TrajectoryResponse.AttemptView updateAttempt(
        @PathVariable Long id,
        @PathVariable Long attemptId,
        @Valid @RequestBody EnrolmentAttemptRequest request
    ) {
        return service.updateAttempt(id, attemptId, request);
    }

    @DeleteMapping("/enrolments/{id}/attempts/{attemptId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAttempt(@PathVariable Long id, @PathVariable Long attemptId) {
        service.deleteAttempt(id, attemptId);
    }
}
