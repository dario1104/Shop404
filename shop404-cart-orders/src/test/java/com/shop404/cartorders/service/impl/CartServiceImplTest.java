package com.shop404.cartorders.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.dto.request.UpdateCartItemRequest;
import com.shop404.cartorders.exception.NotFoundException;
import com.shop404.cartorders.repository.CartRepository;
import com.shop404.cartorders.service.CurrentUserProvider;
import com.shop404.cartorders.service.ProductCatalogClient;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class CartServiceImplTest {
    private final CartRepository carts = Mockito.mock(CartRepository.class);
    private final ProductCatalogClient catalog = Mockito.mock(ProductCatalogClient.class);
    private final CurrentUserProvider currentUser = Mockito.mock(CurrentUserProvider.class);
    private final CartServiceImpl service = new CartServiceImpl(carts, catalog, currentUser);

    @Test
    void doesNotAddProductWhenCatalogReportsItUnavailable() {
        when(catalog.getProductXml(42L)).thenReturn("""
                <prodotto><id>42</id><nome>Prodotto esaurito</nome><prezzo>12.50</prezzo>
                <immagine>/images/prodotto.jpg</immagine><disponibilita>Esaurito</disponibilita></prodotto>
                """);

        assertThrows(IllegalArgumentException.class,
                () -> service.addItem(new AddCartItemRequest(42L, 1)));

        verify(catalog).getProductXml(42L);
        verifyNoInteractions(carts, currentUser);
    }

    @Test
    void doesNotAddProductMissingFromCatalog() {
        when(catalog.getProductXml(42L)).thenThrow(new NotFoundException("Prodotto non trovato"));

        assertThrows(NotFoundException.class,
                () -> service.addItem(new AddCartItemRequest(42L, 1)));

        verifyNoInteractions(carts, currentUser);
    }

    @Test
    void doesNotUpdateQuantityWhenCatalogReportsItUnavailable() {
        when(catalog.getProductXml(42L)).thenReturn("""
                <prodotto><id>42</id><nome>Prodotto esaurito</nome><prezzo>12.50</prezzo>
                <immagine>/images/prodotto.jpg</immagine><disponibilita>Esaurito</disponibilita></prodotto>
                """);

        assertThrows(IllegalArgumentException.class,
                () -> service.updateItem(42L, new UpdateCartItemRequest(3)));

        verify(catalog).getProductXml(42L);
        verifyNoInteractions(carts, currentUser);
    }

    @Test
    void updatesQuantityAndRefreshesSnapshotFromCatalog() {
        var key = UUID.randomUUID();
        var cart = new com.shop404.cartorders.entity.Cart(key, Mockito.mock(com.shop404.cartorders.entity.User.class));
        cart.addItem(new com.shop404.cartorders.entity.CartItem(42, "Vecchio nome",
                new java.math.BigDecimal("10.00"), "/images/vecchio.jpg", 1));
        when(catalog.getProductXml(42L)).thenReturn("""
                <prodotto><id>42</id><nome>Nuovo nome</nome><prezzo>12.50</prezzo>
                <immagine>/images/nuovo.jpg</immagine><disponibilita>Disponibile</disponibilita><stockQuantity>10</stockQuantity></prodotto>
                """);
        when(currentUser.currentUserId()).thenReturn(1L);
        when(carts.findActiveByUser(1L)).thenReturn(java.util.Optional.of(cart));
        org.mockito.Mockito.when(carts.save(cart)).thenReturn(cart);

        var result = service.updateItem(42L, new UpdateCartItemRequest(3));

        assertEquals(1, result.items().size());
        assertEquals(3, result.items().get(0).quantity());
        assertEquals("Nuovo nome", result.items().get(0).productName());
        assertEquals(new java.math.BigDecimal("12.50"), result.items().get(0).unitPrice());
    }
}
