package com.shop404.cartorders;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "spring.datasource.password=${SHOP404_ORDERS_DB_PASSWORD:shop404!}")
class Shop404CartOrdersApplicationTests {

    @Test
    void contextLoads() {
    }

}
