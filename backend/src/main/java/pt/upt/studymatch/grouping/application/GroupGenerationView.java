package pt.upt.studymatch.grouping.application;

import pt.upt.studymatch.grouping.domain.AreaSnapshot;
import pt.upt.studymatch.grouping.domain.GroupGeneration;
import pt.upt.studymatch.grouping.domain.GroupMember;
import pt.upt.studymatch.grouping.domain.StudentGroup;

import java.time.Instant;
import java.util.List;

/** Shape of docs/api/examples/group-generation.json (ADR-0004); built inside the transaction. */
public record GroupGenerationView(
    Long id,
    Instant generatedAt,
    long seed,
    double score,
    String warning,
    List<GroupView> groups
) {

    public record GroupView(Long id, int number, double score, List<GroupAreaView> areas, String explanation,
                            List<MemberView> members) {
    }

    public record GroupAreaView(String code, String name, Double level) {
    }

    public record MemberView(Long studentId, String number, String name, List<MemberAreaView> areas,
                             String explanation) {
    }

    public record MemberAreaView(String code, String name, Double level, Double confidence) {
    }

    /** One line of the history: {@code GET /api/grouping-contexts/{id}/generations}. */
    public record Summary(Long id, Instant generatedAt, double score, int groupCount, String warning) {

        static Summary from(GroupGeneration generation) {
            return new Summary(generation.getId(), generation.getGeneratedAt(), generation.getScore(),
                generation.getGroups().size(), generation.getWarning());
        }
    }

    static GroupGenerationView from(GroupGeneration generation) {
        return new GroupGenerationView(generation.getId(), generation.getGeneratedAt(), generation.getSeed(),
            generation.getScore(), generation.getWarning(),
            generation.getGroups().stream().map(GroupGenerationView::group).toList());
    }

    private static GroupView group(StudentGroup group) {
        return new GroupView(group.getId(), group.getNumber(), group.getScore(),
            group.getAreas().stream().map(a -> new GroupAreaView(a.getCode(), a.getName(), a.getLevel())).toList(),
            group.getExplanation(),
            group.getMembers().stream().map(GroupGenerationView::member).toList());
    }

    private static MemberView member(GroupMember member) {
        return new MemberView(member.getStudentId(), member.getStudentNumber(), member.getStudentName(),
            member.getAreas().stream().map(GroupGenerationView::memberArea).toList(), member.getExplanation());
    }

    private static MemberAreaView memberArea(AreaSnapshot area) {
        return new MemberAreaView(area.getCode(), area.getName(), area.getLevel(), area.getConfidence());
    }
}
