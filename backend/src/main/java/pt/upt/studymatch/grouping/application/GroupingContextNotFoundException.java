package pt.upt.studymatch.grouping.application;

public class GroupingContextNotFoundException extends RuntimeException {

    public GroupingContextNotFoundException(Long id) {
        super("Grouping context with id " + id + " not found");
    }
}
