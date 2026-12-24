package com.sandy.aster.rules;

import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

/**
 * The structure every Aster server follows. An application checks itself with:
 * <pre>
 * &#64;AnalyzeClasses( packages = "com.sandy.aster.sample",
 *                  importOptions = ImportOption.DoNotIncludeTests.class )
 * class ArchitectureTest {
 *     &#64;ArchTest static final ArchTests rules = ArchTests.in( AsterRules.class ) ;
 * }
 * </pre>
 */
public final class AsterRules {

    // Limited to our own code, since libraries have packages with these names too
    private static final String DAO       = "com.sandy..dao.." ;
    private static final String SERVICE   = "com.sandy..service.." ;
    private static final String ENDPOINTS = "com.sandy..endpoints.." ;

    private static final String SPRING_TX  = "org.springframework.transaction.annotation.Transactional" ;
    private static final String JAKARTA_TX = "jakarta.transaction.Transactional" ;

    // The one rule that needs classes to check, so that a wrong package name
    // in the application's test fails instead of passing with nothing checked
    @ArchTest
    public static final ArchRule CORE_INTERNALS_ARE_PRIVATE =
            noClasses().that().resideOutsideOfPackage( "com.sandy.aster.core.." )
                    .should().dependOnClassesThat().resideInAPackage( "com.sandy.aster.core..internal.." )
                    .because( "core may change its internals in any release" ) ;

    @ArchTest
    public static final ArchRule DAO_IS_THE_LOWEST_LAYER =
            noClasses().that().resideInAPackage( DAO )
                    .should().dependOnClassesThat().resideInAnyPackage( SERVICE, ENDPOINTS )
                    .because( "dependencies go endpoints -> service -> dao" )
                    .allowEmptyShould( true ) ;

    @ArchTest
    public static final ArchRule SERVICES_DO_NOT_USE_ENDPOINTS =
            noClasses().that().resideInAPackage( SERVICE )
                    .should().dependOnClassesThat().resideInAPackage( ENDPOINTS )
                    .because( "dependencies go endpoints -> service -> dao" )
                    .allowEmptyShould( true ) ;

    @ArchTest
    public static final ArchRule APIS_DO_NOT_USE_REPOSITORIES =
            noClasses().that().resideInAPackage( ENDPOINTS )
                    .or().areAnnotatedWith( "org.springframework.web.bind.annotation.RestController" )
                    .should().dependOnClassesThat()
                    .areAssignableTo( "org.springframework.data.repository.Repository" )
                    .because( "jobs and APIs share the logic in services" )
                    .allowEmptyShould( true ) ;

    @ArchTest
    public static final ArchRule TRANSACTIONAL_CLASSES_ARE_SERVICES =
            noClasses().that().resideOutsideOfPackage( SERVICE )
                    .should().beAnnotatedWith( SPRING_TX )
                    .orShould().beAnnotatedWith( JAKARTA_TX )
                    .because( "an API that catches its own exception would commit half a change" )
                    .allowEmptyShould( true ) ;

    @ArchTest
    public static final ArchRule TRANSACTIONAL_METHODS_ARE_IN_SERVICES =
            noMethods().that().areDeclaredInClassesThat().resideOutsideOfPackage( SERVICE )
                    .should().beAnnotatedWith( SPRING_TX )
                    .orShould().beAnnotatedWith( JAKARTA_TX )
                    .because( "an API that catches its own exception would commit half a change" )
                    .allowEmptyShould( true ) ;

    @ArchTest
    public static final ArchRule DEPENDENCIES_COME_THROUGH_CONSTRUCTORS =
            noFields().should().beAnnotatedWith( "org.springframework.beans.factory.annotation.Autowired" )
                    .orShould().beAnnotatedWith( "org.springframework.beans.factory.annotation.Value" )
                    .orShould().beAnnotatedWith( "jakarta.inject.Inject" )
                    .orShould().beAnnotatedWith( "jakarta.annotation.Resource" )
                    .because( "a class should show what it needs, and be testable without Spring" )
                    .allowEmptyShould( true ) ;

    private AsterRules() {}
}
