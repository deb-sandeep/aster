package com.sandy.aster.core.nvpconfig;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** The group of the class's settings. Default: the name of the class. */
@Retention( RetentionPolicy.RUNTIME )
@Target( ElementType.TYPE )
public @interface NVPConfigGroup {
    String groupName() ;
}
