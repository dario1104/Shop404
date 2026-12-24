package com.shop404.cartorders.service.impl;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.exception.NotFoundException;
import com.shop404.cartorders.repository.CartRepository;
import com.shop404.cartorders.repository.UserRepository;
import com.shop404.cartorders.service.ProductCatalogClient;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class CartServiceImplTest {
    private final CartRepository carts = Mockito.mock(CartRepository.class);
    private final ProductCatalogClient catalog = Mockito.mock(ProductCatalogClient.class);
    private final UserRepository users = Mockito.mock(UserRepository.class);
    private final CartServiceImpl service = new CartServiceImpl(carts, catalog, users);

    @Test
    void doesNotAddProductWhenCatalogReportsItUnavailable() {
        when(catalog.getProductXml(42L)).thenReturn("""
                <prodotto><id>42</id><nome>Prodotto esaurito</nome><prezzo>12.50</prezzo>
                <immagine>/images/prodotto.jpg</immagine><disponibilita>Esaurito</disponibilita></prodotto>
                """);

        assertThrows(IllegalArgumentException.class,
                () -> service.addItem(UUID.randomUUID(), new AddCartItemRequest(42L, 1)));

        verify(catalog).getProductXml(42L);
        verifyNoInteractions(carts, users);
    }

    @Test
    void doesNotAddProductMissingFromCatalog() {
        when(catalog.getProductXml(42L)).thenThrow(new NotFoundException("Prodotto non trovato"));

        assertThrows(NotFoundException.class,
                () -> service.addItem(UUID.randomUUID(), new AddCartItemRequest(42L, 1)));

        verifyNoInteractions(carts, users);
    }
}
