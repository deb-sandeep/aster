package com.sandy.aster.rules;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AsterRulesTest {

    private final JavaClasses bad = new ClassFileImporter().importPackages( "com.sandy.badapp" ) ;

    @Test
    void eachRuleFindsItsViolationAndNothingElse() {
        finds( AsterRules.CORE_INTERNALS_ARE_PRIVATE, "UsesInternals" ) ;
        finds( AsterRules.DAO_IS_THE_LOWEST_LAYER, "UsesVO" ) ;
        finds( AsterRules.SERVICES_DO_NOT_USE_ENDPOINTS, "UsesEndpoint" ) ;
        finds( AsterRules.APIS_DO_NOT_USE_REPOSITORIES, "UsesRepo" ) ;
        finds( AsterRules.TRANSACTIONAL_CLASSES_ARE_SERVICES, "TxClass" ) ;
        finds( AsterRules.TRANSACTIONAL_METHODS_ARE_IN_SERVICES, "TxMethod" ) ;
        finds( AsterRules.DEPENDENCIES_COME_THROUGH_CONSTRUCTORS, "UsesField" ) ;
    }

    @Test
    void aWrongPackageNameDoesNotPass() {
        JavaClasses none = new ClassFileImporter().importPackages( "com.sandy.nosuchapp" ) ;
        assertThatThrownBy( () -> AsterRules.CORE_INTERNALS_ARE_PRIVATE.check( none ) )
                .isInstanceOf( AssertionError.class ) ;
    }

    private void finds( ArchRule rule, String className ) {
        List<String> found = rule.evaluate( bad ).getFailureReport().getDetails() ;
        assertThat( found ).hasSize( 1 ).allMatch( d -> d.contains( className ) ) ;
    }
}
