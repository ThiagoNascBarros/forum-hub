package br.com.forumhub.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "br.com.forumhub", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String DOMAIN = "br.com.forumhub.*.domain..";
    private static final String APPLICATION = "br.com.forumhub.*.application..";
    private static final String INFRASTRUCTURE = "br.com.forumhub.*.infrastructure..";
    private static final String WEB = "br.com.forumhub.*.web..";

    @ArchTest
    static final ArchRule domain_must_not_depend_on_application_web_or_infrastructure =
            noClasses().that().resideInAPackage(DOMAIN)
                    .should().dependOnClassesThat().resideInAnyPackage(APPLICATION, WEB, INFRASTRUCTURE)
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule application_must_not_depend_on_web_or_infrastructure =
            noClasses().that().resideInAPackage(APPLICATION)
                    .should().dependOnClassesThat().resideInAnyPackage(WEB, INFRASTRUCTURE)
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule infrastructure_must_not_depend_on_web =
            noClasses().that().resideInAPackage(INFRASTRUCTURE)
                    .should().dependOnClassesThat().resideInAnyPackage(WEB)
                    .allowEmptyShould(false);
}
