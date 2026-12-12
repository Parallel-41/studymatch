package pt.upt.studymatch.auth.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The access table of #173, one row per role, method and path. Student 7 is the signed-in student. */
class AccessRulesTest {

    private static final long OWN = 7L;

    private static boolean allows(Role role, String method, String path) {
        return AccessRules.allows(role, role == Role.STUDENT ? OWN : null, method, path);
    }

    @ParameterizedTest(name = "ADMIN {0} {1}")
    @CsvSource({
        "GET,    /api/students",
        "POST,   /api/students",
        "PUT,    /api/students/3",
        "POST,   /api/students/3/attempts",
        "POST,   /api/programmes",
        "PUT,    /api/course-units/2/competencies",
        "DELETE, /api/competencies/4",
        "POST,   /api/grouping-contexts",
        "GET,    /api/anything-new",
    })
    void adminMayDoEverything(String method, String path) {
        assertEquals(true, allows(Role.ADMIN, method, path));
    }

    @ParameterizedTest(name = "TEACHER {0} {1} -> {2}")
    @CsvSource({
        // reads students and the catalogue
        "GET,    /api/students,                         true",
        "GET,    /api/students/3,                       true",
        "GET,    /api/students/3/profile,               true",
        "GET,    /api/students/3/history,               true",
        "GET,    /api/students/3/trajectory,            true",
        "GET,    /api/students/3/groups,                true",
        "GET,    /api/grouping-contexts/4/peer-reviews/summary, true",
        "POST,   /api/students/3/peer-reviews,          false",
        "GET,    /api/course-units,                     true",
        "GET,    /api/course-units/2/competencies,      true",
        "GET,    /api/competencies,                     true",
        "GET,    /api/programmes,                       true",
        "GET,    /api/teachers,                         true",
        "GET,    /api/quizzes,                          true",
        "GET,    /api/quizzes/2,                        true",
        "GET,    /api/students/3/quiz-scores,           true",
        // works on grouping contexts (owning one is checked by #174)
        "POST,   /api/grouping-contexts,                true",
        "PUT,    /api/grouping-contexts/1/participants, true",
        "POST,   /api/grouping-contexts/1/generations,  true",
        "DELETE, /api/grouping-contexts/1/constraints/2, true",
        // but changes no admin data
        "POST,   /api/students,                         false",
        "PUT,    /api/students/3,                       false",
        "POST,   /api/students/3/attempts,              false",
        "POST,   /api/students/3/enrolments,            false",
        "DELETE, /api/enrolments/3,                     false",
        "POST,   /api/enrolments/3/attempts,            false",
        "PUT,    /api/enrolments/3/attempts/4,          false",
        "PUT,    /api/students/3/self-assessment,       false",
        "POST,   /api/students/3/quiz-attempts,         false",
        "POST,   /api/programmes,                       false",
        "PUT,    /api/course-units/2,                   false",
        "PUT,    /api/course-units/2/competencies,      false",
        "POST,   /api/competencies,                     false",
        "PUT,    /api/competency-areas/1,               false",
        // deny by default
        "GET,    /api/anything-new,                     false",
    })
    void teacher(String method, String path, boolean allowed) {
        assertEquals(allowed, allows(Role.TEACHER, method, path));
    }

    @ParameterizedTest(name = "STUDENT {0} {1} -> {2}")
    @CsvSource({
        // own data
        "GET,  /api/students/7,                                       true",
        "GET,  /api/students/7/history,                               true",
        "GET,  /api/students/7/trajectory,                            true",
        "GET,  /api/students/7/profile,                               true",
        "GET,  /api/students/7/profile/competencies/PROG_OO/explanation, true",
        "GET,  /api/students/7/self-assessment,                       true",
        "GET,  /api/students/7/groups,                                true",
        "PUT,  /api/students/7/self-assessment,                       true",
        "GET,  /api/course-units,                                     true",
        "GET,  /api/competencies,                                     true",
        "GET,  /api/quizzes,                                          true",
        "GET,  /api/quizzes/2,                                        true",
        "POST, /api/students/7/quiz-attempts,                         true",
        "GET,  /api/students/7/quiz-scores,                           true",
        "POST, /api/students/7/peer-reviews,                          true",
        "GET,  /api/students/7/peer-reviews,                          true",
        // own data it may not change
        "PUT,  /api/students/7,                                       false",
        "POST, /api/students/7/attempts,                              false",
        "POST, /api/students/7/enrolments,                            false",
        "POST, /api/enrolments/3/withdraw,                            false",
        "POST, /api/enrolments/3/attempts,                            false",
        "DELETE, /api/enrolments/3/attempts/4,                        false",
        "GET,  /api/students/7/quiz-attempts,                         false",
        // another student (also ids that only start like the own one)
        "GET,  /api/students/8/profile,                               false",
        "GET,  /api/students/8/trajectory,                            false",
        "GET,  /api/students/70,                                      false",
        "PUT,  /api/students/8/self-assessment,                       false",
        "POST, /api/students/8/quiz-attempts,                         false",
        "GET,  /api/students/8/quiz-scores,                           false",
        "GET,  /api/students/8/groups,                                false",
        "POST, /api/students/8/peer-reviews,                          false",
        "GET,  /api/students/8/peer-reviews,                          false",
        "GET,  /api/grouping-contexts/4/peer-reviews/summary,         false",
        // lists, admin data and grouping
        "GET,  /api/students,                                         false",
        "POST, /api/students,                                         false",
        "POST, /api/programmes,                                       false",
        "POST, /api/quizzes,                                          false",
        "GET,  /api/grouping-contexts,                                false",
        "GET,  /api/anything-new,                                     false",
    })
    void student(String method, String path, boolean allowed) {
        assertEquals(allowed, allows(Role.STUDENT, method, path));
    }

    @ParameterizedTest(name = "{0} {1} {2}")
    @CsvSource({
        "TEACHER, GET,  /api/auth/me",
        "STUDENT, GET,  /api/auth/me",
        "STUDENT, POST, /api/auth/logout",
    })
    void everySignedInUserMayUseTheirSession(Role role, String method, String path) {
        assertEquals(true, allows(role, method, path));
    }

    @ParameterizedTest
    @CsvSource({"GET", "PUT"})
    void aStudentAccountWithoutAStudentReadsNoStudent(String method) {
        assertEquals(false, AccessRules.allows(Role.STUDENT, null, method, "/api/students/7/self-assessment"));
    }
}
