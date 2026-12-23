package com.shop404.cartorders.repository;
import com.shop404.cartorders.entity.Order; import java.util.*; import org.springframework.data.jpa.repository.*;
public interface OrderRepository extends JpaRepository<Order,Long> {
 @EntityGraph(attributePaths="items") List<Order> findAllByOrderByCreatedAtDesc();
 @Override @EntityGraph(attributePaths="items") Optional<Order> findById(Long id);
}
