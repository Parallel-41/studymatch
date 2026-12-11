package pt.upt.studymatch.grouping.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.upt.studymatch.auth.api.CurrentUser;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.application.AuthenticationRequiredException;
import pt.upt.studymatch.grouping.application.PeerReviewService;
import pt.upt.studymatch.grouping.application.PeerReviewSummaryView;
import pt.upt.studymatch.grouping.application.PeerReviewView;

import java.util.List;

/** Peer review inside groups (#178): the student's own reviews, and the teacher's summary per context. */
@RestController
public class PeerReviewController {

    private final PeerReviewService reviewService;

    public PeerReviewController(PeerReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/api/students/{studentId}/peer-reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public PeerReviewView review(@PathVariable Long studentId, @Valid @RequestBody PeerReviewRequest request,
                                 HttpServletRequest httpRequest) {
        return reviewService.review(studentId, request.formationId(), request.revieweeId(), request.score(),
            request.comment(), actor(httpRequest));
    }

    @GetMapping("/api/students/{studentId}/peer-reviews")
    public List<PeerReviewView> madeBy(@PathVariable Long studentId, HttpServletRequest httpRequest) {
        return reviewService.madeBy(studentId, actor(httpRequest));
    }

    @GetMapping("/api/grouping-contexts/{contextId}/peer-reviews/summary")
    public List<PeerReviewSummaryView> summary(@PathVariable Long contextId, HttpServletRequest httpRequest) {
        return reviewService.summary(contextId, actor(httpRequest));
    }

    private static AuthenticatedUser actor(HttpServletRequest httpRequest) {
        return CurrentUser.from(httpRequest).orElseThrow(AuthenticationRequiredException::new);
    }
}
