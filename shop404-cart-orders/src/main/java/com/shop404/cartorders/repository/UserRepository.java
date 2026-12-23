package com.shop404.cartorders.repository;
import com.shop404.cartorders.entity.User; import org.springframework.data.jpa.repository.JpaRepository;
public interface UserRepository extends JpaRepository<User,Long> {}
