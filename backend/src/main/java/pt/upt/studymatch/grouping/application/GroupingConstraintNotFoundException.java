package pt.upt.studymatch.grouping.application;

public class GroupingConstraintNotFoundException extends RuntimeException {
    public GroupingConstraintNotFoundException(Long id) {
        super("Grouping constraint with id " + id + " not found");
    }
}
