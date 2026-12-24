package com.shop404.cartorders.repository;

import com.shop404.cartorders.entity.Cart;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface CartRepository extends JpaRepository<Cart, Long> {
    @EntityGraph(attributePaths = "items")
    @Query("select c from Cart c where c.user.id = :userId and c.status = 'ACTIVE'")
    Optional<Cart> findActiveByUserId(@Param("userId") long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("select c from Cart c where c.user.id = :userId and c.status = 'ACTIVE'")
    Optional<Cart> findActiveByUserIdForCheckout(@Param("userId") long userId);
}
