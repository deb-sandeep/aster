package com.sandy.aster.core.nvpconfig;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method to call after one of the bean's settings has changed. The
 * method takes the changed NVPCfg, or nothing.
 */
@Retention( RetentionPolicy.RUNTIME )
@Target( ElementType.METHOD )
public @interface NVPConfigChangeListener {}
