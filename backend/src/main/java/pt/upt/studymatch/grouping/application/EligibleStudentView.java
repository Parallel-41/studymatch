package pt.upt.studymatch.grouping.application;

/** Read model for the participant picker on a grouping context. */
public record EligibleStudentView(
    Long id,
    String number,
    String name,
    String email,
    boolean coldStart,
    boolean selected
) {
}
