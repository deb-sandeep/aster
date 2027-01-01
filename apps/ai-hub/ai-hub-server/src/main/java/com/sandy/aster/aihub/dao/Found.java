package com.sandy.aster.aihub.dao;

import java.util.List;

/**
 * One page of a list.
 *
 * @param total  Of all pages
 * @param lastId The newest of all pages, 0 if there is none. What comes later wasn't seen by who asked
 */
public record Found<T>( List<T> rows, long total, long lastId ) {}
