package pt.upt.studymatch.grouping.application;

public class GroupFormationNotFoundException extends RuntimeException {

    public GroupFormationNotFoundException(Long formationId) {
        super("Formation " + formationId + " not found.");
    }

    public GroupFormationNotFoundException(Long contextId, Long formationId) {
        super("Formation " + formationId + " not found in grouping context " + contextId + ".");
    }
}
