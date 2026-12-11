package pt.upt.studymatch.imports.api;

import org.springframework.http.HttpStatus;
import pt.upt.studymatch.imports.application.ImportReport;
import pt.upt.studymatch.imports.domain.ImportError;

import java.time.Instant;
import java.util.List;

/** A refused file: the fields of {@link pt.upt.studymatch.common.api.ApiError} and the errors of the file. */
public record ImportErrorResponse(
    Instant timestamp,
    int status,
    String error,
    String message,
    String path,
    int rows,
    int valid,
    List<ImportError> errors
) {

    static ImportErrorResponse badRequest(Instant timestamp, String message, String path, ImportReport report) {
        HttpStatus status = HttpStatus.BAD_REQUEST;
        return new ImportErrorResponse(timestamp, status.value(), status.getReasonPhrase(), message, path,
            report.rows(), report.valid(), report.errors());
    }
}
