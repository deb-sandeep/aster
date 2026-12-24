package com.sandy.aster.core.nvpconfig;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Fills a field of a singleton bean with a setting kept in the database. The
 * field's initial value is the default, saved on first use, so it is
 * required. Fields are filled before the server accepts requests.
 */
@Retention( RetentionPolicy.RUNTIME )
@Target( ElementType.FIELD )
public @interface NVPConfig {

    /** Default: the group of the class. */
    String groupName() default "" ;

    /** Default: the name of the field. */
    String configName() default "" ;

    /** Shown on settings pages. Saved when the setting is first created. */
    String description() default "" ;

    boolean updateOnChange() default true ;
}
