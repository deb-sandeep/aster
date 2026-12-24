package com.sandy.aster.core.nvpconfig.internal;

import com.sandy.aster.core.nvpconfig.NVPCfg;
import com.sandy.aster.core.nvpconfig.NVPConfig;
import com.sandy.aster.core.nvpconfig.NVPConfigChangeListener;
import com.sandy.aster.core.nvpconfig.NVPConfigGroup;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** An annotated field of one bean. */
record NVPField( Object bean, Field field, String groupName, String configName,
                 String description, boolean updateOnChange ) {

    static List<NVPField> of( Object bean ) {
        List<NVPField> found = new ArrayList<>() ;
        ReflectionUtils.doWithFields( bean.getClass(), f -> {
            NVPConfig a = f.getAnnotation( NVPConfig.class ) ;
            f.setAccessible( true ) ;
            found.add( new NVPField( bean, f,
                    a.groupName().isEmpty() ? defaultGroup( bean.getClass() ) : a.groupName(),
                    a.configName().isEmpty() ? f.getName() : a.configName(),
                    a.description(), a.updateOnChange() ) ) ;
        }, f -> f.isAnnotationPresent( NVPConfig.class ) ) ;
        return found ;
    }

    private static String defaultGroup( Class<?> cls ) {
        NVPConfigGroup a = cls.getAnnotation( NVPConfigGroup.class ) ;
        return a != null ? a.groupName() : cls.getSimpleName() ;
    }

    boolean uses( String group, String config ) {
        // As the database compares them
        return groupName.equalsIgnoreCase( group ) && configName.equalsIgnoreCase( config ) ;
    }

    Object defaultValue() {
        Object value = ReflectionUtils.getField( field, bean ) ;
        if( value == null ) {
            throw new IllegalStateException( "Setting " + this + " needs a default value" ) ;
        }
        return value ;
    }

    void set( String text ) {
        ReflectionUtils.setField( field, bean, NVPConverter.fromText( text, field.getType() ) ) ;
    }

    static void notifyBean( Object bean, NVPCfg cfg ) {
        ReflectionUtils.doWithMethods( bean.getClass(), m -> {
            m.setAccessible( true ) ;
            ReflectionUtils.invokeMethod( m, bean, argsFor( m, cfg ) ) ;
        }, m -> m.isAnnotationPresent( NVPConfigChangeListener.class ) ) ;
    }

    private static Object[] argsFor( Method m, NVPCfg cfg ) {
        return m.getParameterCount() == 0 ? new Object[0] : new Object[]{ cfg } ;
    }

    @Override
    public String toString() {
        return field.getDeclaringClass().getSimpleName() + "." + field.getName() ;
    }
}
