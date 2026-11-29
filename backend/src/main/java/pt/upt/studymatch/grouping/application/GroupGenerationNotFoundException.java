package pt.upt.studymatch.grouping.application;

public class GroupGenerationNotFoundException extends RuntimeException {

    public GroupGenerationNotFoundException(Long contextId, Long generationId) {
        super("Generation " + generationId + " not found in grouping context " + contextId);
    }
}
