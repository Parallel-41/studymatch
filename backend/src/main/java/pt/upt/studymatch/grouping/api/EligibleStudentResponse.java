package pt.upt.studymatch.grouping.api;

import pt.upt.studymatch.grouping.application.EligibleStudentView;

/** Participant picker item for a grouping context (#174). */
public record EligibleStudentResponse(
    Long id,
    String number,
    String name,
    String email,
    boolean coldStart,
    boolean selected
) {
    public static EligibleStudentResponse from(EligibleStudentView view) {
        return new EligibleStudentResponse(
            view.id(),
            view.number(),
            view.name(),
            view.email(),
            view.coldStart(),
            view.selected()
        );
    }
}
