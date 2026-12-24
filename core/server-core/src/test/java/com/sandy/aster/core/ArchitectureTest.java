package com.sandy.aster.core;

import com.sandy.aster.rules.AsterRules;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** The rules that apply to core too. The others are about an application's layers. */
@AnalyzeClasses( packages = "com.sandy.aster.core",
                 importOptions = ImportOption.DoNotIncludeTests.class )
class ArchitectureTest {
    @ArchTest static final ArchRule apis = AsterRules.APIS_DO_NOT_USE_REPOSITORIES ;
    @ArchTest static final ArchRule constructors = AsterRules.DEPENDENCIES_COME_THROUGH_CONSTRUCTORS ;
}
