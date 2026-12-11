package pt.upt.studymatch.grouping.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import pt.upt.studymatch.grouping.application.GroupFormationService;
import pt.upt.studymatch.grouping.application.StudentGroupView;

import java.util.List;

/** The student's accepted groups with the explanation (#192); who may read whom is in AccessRules. */
@RestController
public class StudentGroupsController {

    private final GroupFormationService formationService;

    public StudentGroupsController(GroupFormationService formationService) {
        this.formationService = formationService;
    }

    @GetMapping("/api/students/{studentId}/groups")
    public List<StudentGroupView> groups(@PathVariable Long studentId) {
        return formationService.studentGroups(studentId);
    }
}
