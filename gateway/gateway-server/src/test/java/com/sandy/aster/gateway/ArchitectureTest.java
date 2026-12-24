package com.sandy.aster.gateway;

import com.sandy.aster.rules.AsterRules;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;

@AnalyzeClasses( packages = "com.sandy.aster.gateway", importOptions = ImportOption.DoNotIncludeTests.class )
class ArchitectureTest {
    @ArchTest static final ArchTests rules = ArchTests.in( AsterRules.class ) ;
}
