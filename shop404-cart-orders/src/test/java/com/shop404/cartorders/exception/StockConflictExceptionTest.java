package com.shop404.cartorders.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shop404.cartorders.dto.request.StockReservation;
import com.shop404.cartorders.service.impl.ProductCatalogClientImpl;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class StockConflictExceptionTest {
    @Test
    void handlerReturnsHttp409() {
        var response = new ApiExceptionHandler().stockConflict(new StockConflictException("Stock insufficiente"));

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertTrue(response.getBody().contains("<messaggio>Stock insufficiente</messaggio>"));
    }

    @Test
    void catalogClientConvertsJakarta409ToStockConflict() {
        WebClient client = WebClient.builder().exchangeFunction(request -> Mono.just(
                ClientResponse.create(HttpStatus.CONFLICT)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_XML_VALUE)
                        .body("<errore><messaggio>Conflitto stock</messaggio></errore>")
                        .build())).build();
        var service = new ProductCatalogClientImpl(client);

        assertThrows(StockConflictException.class,
                () -> service.reserveStock(List.of(new StockReservation(1, 1))));
    }
}
