package com.shop404.cartorders.repository;
import com.shop404.cartorders.entity.Cart; import jakarta.persistence.LockModeType; import java.util.*; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param;
public interface CartRepository extends JpaRepository<Cart,Long> {
 @EntityGraph(attributePaths="items") @Query("select c from Cart c where c.anonymousKey=:key and c.status='ACTIVE'") Optional<Cart> findActiveByKey(@Param("key") UUID key);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select c from Cart c where c.anonymousKey=:key and c.status='ACTIVE'") Optional<Cart> findActiveByKeyForCheckout(@Param("key") UUID key);
 @Query("select count(c) from Cart c where c.anonymousKey=:key") long countByAnonymousKey(@Param("key") UUID key);
}
