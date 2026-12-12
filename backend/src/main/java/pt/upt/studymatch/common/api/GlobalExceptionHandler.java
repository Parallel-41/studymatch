package pt.upt.studymatch.common.api;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import pt.upt.studymatch.academic.application.AttemptNotFoundException;
import pt.upt.studymatch.academic.application.CourseUnitNotFoundException;
import pt.upt.studymatch.academic.application.EnrolmentNotFoundException;
import pt.upt.studymatch.academic.application.ProgrammeNotFoundException;
import pt.upt.studymatch.auth.application.AccountLockedException;
import pt.upt.studymatch.auth.application.AuthenticationRequiredException;
import pt.upt.studymatch.auth.application.InvalidCredentialsException;
import pt.upt.studymatch.competency.application.CatalogueEntryNotFoundException;
import pt.upt.studymatch.grouping.application.GroupFormationNotFoundException;
import pt.upt.studymatch.grouping.application.GroupGenerationNotFoundException;
import pt.upt.studymatch.grouping.application.GroupingConstraintNotFoundException;
import pt.upt.studymatch.grouping.application.ContextAccessDeniedException;
import pt.upt.studymatch.grouping.application.DuplicatePeerReviewException;
import pt.upt.studymatch.grouping.application.GroupingContextNotFoundException;
import pt.upt.studymatch.grouping.domain.InvalidMoveException;
import pt.upt.studymatch.grouping.domain.InvalidContextStateException;
import pt.upt.studymatch.grouping.domain.InvalidPeerReviewException;
import pt.upt.studymatch.grouping.domain.NotEnoughStudentsException;
import pt.upt.studymatch.grouping.domain.UnsatisfiableConstraintsException;
import pt.upt.studymatch.profile.application.CompetencyNotFoundException;
import pt.upt.studymatch.profile.application.QuizNotFoundException;
import pt.upt.studymatch.student.application.DuplicateStudentException;
import pt.upt.studymatch.student.application.StudentNotFoundException;

import java.time.Clock;
import java.time.Instant;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER =
        LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleRequestValidation(
        MethodArgumentNotValidException exception,
        WebRequest request
    ) {
        String message = exception.getBindingResult().getFieldErrors().stream()
            .map(this::formatFieldError)
            .distinct()
            .collect(Collectors.joining("; "));

        if (message.isBlank()) {
            message = "Request validation failed.";
        }

        return response(HttpStatus.BAD_REQUEST, message, request);
    }

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        ConstraintViolationException.class,
        MethodArgumentTypeMismatchException.class,
        MultipartException.class
    })
    public ResponseEntity<ApiError> handleMalformedRequest(
        Exception exception,
        WebRequest request
    ) {
        return response(
            HttpStatus.BAD_REQUEST,
            "Invalid request data.",
            request
        );
    }

    /** A file larger than {@code spring.servlet.multipart.max-file-size} (#179). */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleFileTooLarge(
        MaxUploadSizeExceededException exception,
        WebRequest request
    ) {
        return response(
            HttpStatus.BAD_REQUEST,
            "The file must not be larger than 1 MB.",
            request
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgument(
        IllegalArgumentException exception,
        WebRequest request
    ) {
        return response(
            HttpStatus.BAD_REQUEST,
            exception.getMessage(),
            request
        );
    }

    @ExceptionHandler({
        StudentNotFoundException.class,
        EnrolmentNotFoundException.class,
        AttemptNotFoundException.class,
        CompetencyNotFoundException.class,
        GroupingContextNotFoundException.class,
        GroupingConstraintNotFoundException.class,
        GroupGenerationNotFoundException.class,
        GroupFormationNotFoundException.class,
        ProgrammeNotFoundException.class,
        CourseUnitNotFoundException.class,
        CatalogueEntryNotFoundException.class,
        QuizNotFoundException.class
    })
    public ResponseEntity<ApiError> handleNotFound(
        RuntimeException exception,
        WebRequest request
    ) {
        return response(
            HttpStatus.NOT_FOUND,
            exception.getMessage(),
            request
        );
    }

    /** Valid request, but groups cannot be formed (ADR-0004, D2/D3); nothing is saved. */
    @ExceptionHandler({
        NotEnoughStudentsException.class,
        UnsatisfiableConstraintsException.class,
        InvalidMoveException.class,
        InvalidPeerReviewException.class
    })
    public ResponseEntity<ApiError> handleUnprocessable(
        RuntimeException exception,
        WebRequest request
    ) {
        return response(
            HttpStatus.UNPROCESSABLE_ENTITY,
            exception.getMessage(),
            request
        );
    }

    /** Wrong e-mail or password, or a missing, unknown or expired session token (ADR-0005). */
    @ExceptionHandler({InvalidCredentialsException.class, AuthenticationRequiredException.class})
    public ResponseEntity<ApiError> handleUnauthenticated(
        RuntimeException exception,
        WebRequest request
    ) {
        return response(
            HttpStatus.UNAUTHORIZED,
            exception.getMessage(),
            request
        );
    }

    /** Too many wrong passwords in a row: the account is locked for a few minutes (ADR-0005). */
    @ExceptionHandler(AccountLockedException.class)
    public ResponseEntity<ApiError> handleAccountLocked(
        AccountLockedException exception,
        WebRequest request
    ) {
        return response(
            HttpStatus.TOO_MANY_REQUESTS,
            exception.getMessage(),
            request
        );
    }

    @ExceptionHandler(DuplicateStudentException.class)
    public ResponseEntity<ApiError> handleDuplicateStudent(
        DuplicateStudentException exception,
        WebRequest request
    ) {
        return response(
            HttpStatus.CONFLICT,
            exception.getMessage(),
            request
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrityViolation(
        DataIntegrityViolationException exception,
        WebRequest request
    ) {
        return response(
            HttpStatus.CONFLICT,
            "The request conflicts with existing data.",
            request
        );
    }

    @ExceptionHandler(ContextAccessDeniedException.class)
    public ResponseEntity<ApiError> handleForbidden(
        ContextAccessDeniedException exception,
        WebRequest request
    ) {
        return response(
            HttpStatus.FORBIDDEN,
            exception.getMessage(),
            request
        );
    }

    @ExceptionHandler({InvalidContextStateException.class, DuplicatePeerReviewException.class})
    public ResponseEntity<ApiError> handleInvalidContextState(
        RuntimeException exception,
        WebRequest request
    ) {
        return response(
            HttpStatus.CONFLICT,
            exception.getMessage(),
            request
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpectedError(
        Exception exception,
        WebRequest request
    ) {
        if (exception instanceof ErrorResponse errorResponse) {
            HttpStatus status = HttpStatus.resolve(
                errorResponse.getStatusCode().value()
            );

            if (status != null && status.is4xxClientError()) {
                return response(
                    status,
                    status.getReasonPhrase(),
                    request
                );
            }
        }

        LOGGER.error(
            "Unexpected API error for {}",
            request.getDescription(false),
            exception
        );

        return response(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "An unexpected error occurred.",
            request
        );
    }

    private String formatFieldError(FieldError error) {
        return error.getField() + ": " + error.getDefaultMessage();
    }

    private ResponseEntity<ApiError> response(
        HttpStatus status,
        String message,
        WebRequest request
    ) {
        String path = request.getDescription(false).replace("uri=", "");

        ApiError error = new ApiError(
            Instant.now(clock),
            status.value(),
            status.getReasonPhrase(),
            message,
            path
        );

        return ResponseEntity.status(status).body(error);
    }
}
