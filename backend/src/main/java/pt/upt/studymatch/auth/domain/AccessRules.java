package pt.upt.studymatch.auth.domain;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What each role may do on the API (#173), checked by the sign-in filter after the token. Anything not listed
 * is refused for TEACHER and STUDENT (deny by default), so a new endpoint needs a rule here before those roles
 * can use it. Owning a grouping context (a teacher sees only their own) is checked by the grouping feature (#174).
 */
public final class AccessRules {

    /** Reference data every signed-in user may read, quizzes included (#177). */
    private static final Pattern CATALOGUE = Pattern.compile(
        "/api/(course-units(/\\d+/competencies)?|competencies|programmes|teachers|quizzes(/\\d+)?)");

    /** One student and what hangs from it: group 1 is the id, group 2 the rest of the path. */
    private static final Pattern STUDENT = Pattern.compile("/api/students/(\\d+)(/.*)?");

    /** What a student may read about themselves. */
    private static final Pattern OWN_READABLE = Pattern.compile(
        "(/history|/trajectory|/profile(/competencies/[^/]+/explanation)?|/self-assessment|/quiz-scores|/groups|/peer-reviews)?");

    private static final Pattern GROUPING = Pattern.compile("/api/grouping-contexts(/.*)?");

    private static final Set<String> READ = Set.of("GET");

    private AccessRules() {
    }

    /**
     * @param studentId the student of a STUDENT account, null for the other roles
     * @param path      the request path without the context path, e.g. {@code /api/students/3/profile}
     */
    public static boolean allows(Role role, Long studentId, String method, String path) {
        if (role == Role.ADMIN || path.startsWith("/api/auth/")) {
            return true;
        }
        if (READ.contains(method) && CATALOGUE.matcher(path).matches()) {
            return true;
        }
        Matcher student = STUDENT.matcher(path);
        if (student.matches()) {
            String rest = student.group(2) == null ? "" : student.group(2);
            return role == Role.TEACHER
                ? READ.contains(method)
                : ownStudent(studentId, student.group(1)) && studentMay(method, rest);
        }
        return role == Role.TEACHER
            && (("GET".equals(method) && "/api/students".equals(path)) || GROUPING.matcher(path).matches());
    }

    private static boolean ownStudent(Long studentId, String pathId) {
        return studentId != null && studentId.toString().equals(pathId);
    }

    /** A student reads their own data and answers their self-assessment, quizzes and peer reviews (#178). */
    private static boolean studentMay(String method, String rest) {
        return (READ.contains(method) && OWN_READABLE.matcher(rest).matches())
            || ("PUT".equals(method) && "/self-assessment".equals(rest))
            || ("POST".equals(method) && ("/quiz-attempts".equals(rest) || "/peer-reviews".equals(rest)));
    }
}
