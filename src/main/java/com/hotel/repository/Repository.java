package com.hotel.repository;

import java.util.List;
import java.util.Optional;

/**
 * Pattern: Repository (generic contract: full CRUD).
 *
 * Problem: business classes must not contain SQL or know which database is used.
 * They depend on these interfaces (Dependency Inversion); only the Jdbc* classes know SQL.
 */
public interface Repository<T, ID> {

    /** Create: inserts the entity and returns it with its generated id. */
    T create(T entity);

    /** Read. */
    Optional<T> findById(ID id);

    List<T> findAll();

    /** Update. */
    void update(T entity);

    /** Delete. Returns true if a row was removed. */
    boolean deleteById(ID id);
}
