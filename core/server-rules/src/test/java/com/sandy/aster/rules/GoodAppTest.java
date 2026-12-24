package com.sandy.aster.rules;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;

/** Uses the rules the way an application does. */
@AnalyzeClasses( packages = "com.sandy.goodapp" )
class GoodAppTest {
    @ArchTest static final ArchTests rules = ArchTests.in( AsterRules.class ) ;
}
