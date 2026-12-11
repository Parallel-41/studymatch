package pt.upt.studymatch.imports.application;

import pt.upt.studymatch.imports.domain.ImportError;

import java.util.List;

/**
 * What a file would import.
 *
 * @param rows  the students in the file
 * @param valid how many of them have no error
 */
public record ImportReport(int rows, int valid, List<ImportError> errors) {

    public boolean hasErrors() {
        return !errors.isEmpty();
    }
}
