package com.sandy.aster.gateway.service.session;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.type.AnnotatedTypeMetadata;

/** Whether a developer chooses who to be, instead of logging in. */
public final class DevLogin {

    private DevLogin() {}

    private static boolean isOn( Environment env ) {
        return env.acceptsProfiles( Profiles.of( "dev" ) ) &&
               env.getProperty( "aster.gateway.dev-login", Boolean.class, true ) ;
    }

    public static class On implements Condition {
        @Override
        public boolean matches( ConditionContext context, AnnotatedTypeMetadata metadata ) {
            return isOn( context.getEnvironment() ) ;
        }
    }

    public static class Off implements Condition {
        @Override
        public boolean matches( ConditionContext context, AnnotatedTypeMetadata metadata ) {
            return !isOn( context.getEnvironment() ) ;
        }
    }
}
