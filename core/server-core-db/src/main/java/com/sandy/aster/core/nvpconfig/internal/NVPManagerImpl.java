package com.sandy.aster.core.nvpconfig.internal;

import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.nvpconfig.NVPCfg;
import com.sandy.aster.core.nvpconfig.NVPManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@Slf4j
public class NVPManagerImpl implements NVPManager, SmartInitializingSingleton {

    private final NVPConfigRepo repo ;
    private final TransactionTemplate tx ;
    private final ConfigurableListableBeanFactory beans ;

    private final List<NVPField> fields = new CopyOnWriteArrayList<>() ;
    private final Map<String, List<Consumer<NVPCfg>>> listeners = new ConcurrentHashMap<>() ;

    // Keeps fields in step with the order in which changes are committed
    private final ReentrantLock changeLock = new ReentrantLock() ;

    public NVPManagerImpl( NVPConfigRepo repo, PlatformTransactionManager txManager,
                           ConfigurableListableBeanFactory beans ) {
        this.repo = repo ;
        this.tx = new TransactionTemplate( txManager ) ;
        this.beans = beans ;
    }

    /** Runs once every bean exists, and before the web server starts. */
    @Override
    public void afterSingletonsInstantiated() {
        for( String name : beans.getSingletonNames() ) {
            Object bean = beans.getSingleton( name ) ;
            if( bean == null ) continue ;

            // A proxy has copies of the fields that the real object never sees
            Object target = AopProxyUtils.getSingletonTarget( bean ) ;
            for( NVPField f : NVPField.of( target != null ? target : bean ) ) {
                f.set( create( f.groupName(), f.configName(), f.defaultValue(),
                               f.description() ).value() ) ;
                fields.add( f ) ;
                log.debug( "Setting {}.{} -> {}", f.groupName(), f.configName(), f ) ;
            }
        }
    }

    @Override
    public List<NVPCfg> getAll() {
        return repo.findAllByOrderByGroupNameAscConfigNameAsc().stream()
                   .map( NVPConfigEntity::toCfg ).toList() ;
    }

    @Override
    public List<NVPCfg> getGroup( String groupName ) {
        return repo.findByGroupNameOrderByConfigNameAsc( groupName ).stream()
                   .map( NVPConfigEntity::toCfg ).toList() ;
    }

    @Override
    public Optional<NVPCfg> getConfig( String groupName, String configName ) {
        return repo.findByGroupNameAndConfigName( groupName, configName )
                   .map( NVPConfigEntity::toCfg ) ;
    }

    @Override
    public NVPCfg getConfig( String groupName, String configName, Object defaultValue ) {
        return create( groupName, configName, defaultValue, "" ) ;
    }

    private NVPCfg create( String groupName, String configName, Object defaultValue,
                           String description ) {
        return getConfig( groupName, configName ).orElseGet( () -> {
            tx.executeWithoutResult( s -> repo.insertIfMissing(
                    groupName, configName, NVPConverter.toText( defaultValue ), description ) ) ;
            return getConfig( groupName, configName ).orElseThrow() ;
        } ) ;
    }

    @Override
    public NVPCfg setValue( String groupName, String configName, Object value ) {
        String text = NVPConverter.toText( value ) ;
        checkFits( groupName, configName, text ) ;

        changeLock.lock() ;
        try {
            return tx.execute( s -> {
                NVPConfigEntity e = repo.findByGroupNameAndConfigName( groupName, configName )
                        .orElseThrow( () -> new NotFoundException(
                                "Setting " + groupName + "." + configName + " not found" ) ) ;
                e.setValue( text ) ;
                NVPCfg cfg = repo.save( e ).toCfg() ;
                TransactionSynchronizationManager.registerSynchronization(
                        new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                applyChange( cfg ) ;
                            }
                        } ) ;
                return cfg ;
            } ) ;
        }
        finally {
            changeLock.unlock() ;
        }
    }

    private void checkFits( String groupName, String configName, String text ) {
        for( NVPField f : fields ) {
            if( !f.uses( groupName, configName ) ) continue ;
            try {
                NVPConverter.fromText( text, f.field().getType() ) ;
            }
            catch( IllegalArgumentException e ) {
                throw new InvalidRequestException( configName + ": " + e.getMessage() ) ;
            }
        }
    }

    // One failing listener must not keep the others from hearing about it
    private void applyChange( NVPCfg cfg ) {
        List<NVPField> affected = fields.stream()
                .filter( NVPField::updateOnChange )
                .filter( f -> f.uses( cfg.groupName(), cfg.configName() ) )
                .toList() ;
        affected.forEach( f -> f.set( cfg.value() ) ) ;

        Set<Object> notified = affected.stream().map( NVPField::bean )
                .collect( Collectors.toCollection( () -> Collections.newSetFromMap(
                        new IdentityHashMap<>() ) ) ) ;
        notified.forEach( b -> safely( cfg, () -> NVPField.notifyBean( b, cfg ) ) ) ;
        listeners.getOrDefault( key( cfg.groupName() ), List.of() )
                 .forEach( l -> safely( cfg, () -> l.accept( cfg ) ) ) ;
    }

    private void safely( NVPCfg cfg, Runnable action ) {
        try {
            action.run() ;
        }
        catch( RuntimeException e ) {
            log.error( "Listener failed for setting {}.{}", cfg.groupName(), cfg.configName(), e ) ;
        }
    }

    @Override
    public void addChangeListener( String groupName, Consumer<NVPCfg> listener ) {
        listeners.computeIfAbsent( key( groupName ), k -> new CopyOnWriteArrayList<>() )
                 .add( listener ) ;
    }

    @Override
    public void removeChangeListener( Consumer<NVPCfg> listener ) {
        listeners.values().forEach( l -> l.remove( listener ) ) ;
    }

    private String key( String groupName ) {
        return groupName.toLowerCase() ;
    }
}
