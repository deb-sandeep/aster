package com.sandy.aster.aihub.service.audit;

import org.springframework.stereotype.Component;

import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

/** Keeps pruning from deleting an image that a new job begins to use. */
@Component
public class ImageLock {

    private final ReadWriteLock lock = new ReentrantReadWriteLock( true ) ;

    public <T> T using( Supplier<T> action ) {
        lock.readLock().lock() ;
        try { return action.get() ; }
        finally { lock.readLock().unlock() ; }
    }

    <T> T deleting( Supplier<T> action ) {
        lock.writeLock().lock() ;
        try { return action.get() ; }
        finally { lock.writeLock().unlock() ; }
    }
}
