package pt.upt.studymatch.competency.application;

/** A competency area or a competency that does not exist (404). */
public class CatalogueEntryNotFoundException extends RuntimeException {

    public CatalogueEntryNotFoundException(String what, Long id) {
        super(what + " with id " + id + " not found");
    }
}
