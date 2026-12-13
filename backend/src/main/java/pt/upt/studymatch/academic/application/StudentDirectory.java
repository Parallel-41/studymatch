package pt.upt.studymatch.academic.application;

/**
 * What the academic feature needs to know about students (#213). The student feature implements it, so the
 * dependency points from student to academic only and the two features no longer form a cycle.
 */
public interface StudentDirectory {

    /** Throws the student feature's not-found exception (answered as 404) when there is no student with this id. */
    void requireExists(Long studentId);
}
