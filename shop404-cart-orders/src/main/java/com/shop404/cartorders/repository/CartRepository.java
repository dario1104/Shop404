package com.shop404.cartorders.repository;

import com.shop404.cartorders.entity.Cart;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CartRepository extends JpaRepository<Cart, Long> {

    @EntityGraph(attributePaths = "items")
    @Query("select c from Cart c where c.anonymousKey = :key and c.status = 'ACTIVE'")
    Optional<Cart> findActiveByKey(@Param("key") UUID key);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("select c from Cart c where c.anonymousKey = :key and c.status = 'ACTIVE'")
    Optional<Cart> findActiveByKeyForCheckout(@Param("key") UUID key);

    @Query("select count(c) from Cart c where c.anonymousKey = :key")
    long countByAnonymousKey(@Param("key") UUID key);
}
