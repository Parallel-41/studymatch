package pt.upt.studymatch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.dependencies.Slice;
import com.tngtech.archunit.library.freeze.FreezingArchRule;
import java.util.List;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;

/**
 * Layer rules of docs/architecture/README.md, checked on the production classes (#208).
 *
 * <p>Rules with violations on {@code main} today are frozen: the known violations are stored in
 * {@code src/test/resources/archunit_store} and only new ones fail the build. Each one has its own
 * issue (see docs/architecture/README.md, "Checked rules").
 */
@AnalyzeClasses(packages = "pt.upt.studymatch", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final List<String> FEATURES =
            List.of("student", "academic", "competency", "profile", "grouping", "auth");

    /** Rule 1: the domain depends on nothing else in the project but other domain classes. Frozen: #212. */
    @ArchTest
    static final ArchRule domain_does_not_depend_on_outer_layers = FreezingArchRule.freeze(
            noClasses().that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat().resideInAnyPackage("..api..", "..application..", "..infrastructure..")
                    .because("dependencies point inwards and the domain is pure Java logic"));

    /** Rule 2: controllers go through an application service. */
    @ArchTest
    static final ArchRule api_does_not_use_repositories = noClasses().that().resideInAPackage("..api..")
            .should().dependOnClassesThat().areAssignableTo(Repository.class)
            .orShould().dependOnClassesThat().resideInAPackage("..infrastructure..")
            .because("controllers never call repositories directly");

    /** Rule 3: every controller and controller advice lives in an api package. */
    @ArchTest
    static final ArchRule controllers_only_in_api = classes()
            .that().areMetaAnnotatedWith(Controller.class)
            .or().areMetaAnnotatedWith(ControllerAdvice.class)
            .should().resideInAPackage("..api..")
            .because("the api layer is the only entry point over HTTP");

    /** Rule 4: no cycles between the feature packages (common is shared and left out). Frozen: #213. */
    @ArchTest
    static final ArchRule no_cycles_between_features = FreezingArchRule.freeze(
            slices().matching("pt.upt.studymatch.(*)..")
                    .that(new DescribedPredicate<Slice>("are feature packages " + FEATURES) {
                        @Override
                        public boolean test(Slice slice) {
                            return FEATURES.contains(slice.getNamePart(1));
                        }
                    })
                    .should().beFreeOfCycles()
                    .because("a feature must be changeable without changing the features it is used by"));
}
