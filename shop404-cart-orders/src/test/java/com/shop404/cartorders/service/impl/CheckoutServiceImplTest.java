package com.shop404.cartorders.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shop404.cartorders.dto.request.StockReservation;
import com.shop404.cartorders.entity.Cart;
import com.shop404.cartorders.entity.CartItem;
import com.shop404.cartorders.entity.Order;
import com.shop404.cartorders.entity.User;
import com.shop404.cartorders.repository.CartRepository;
import com.shop404.cartorders.repository.OrderRepository;
import com.shop404.cartorders.service.CurrentUserProvider;
import com.shop404.cartorders.service.ProductCatalogClient;
import jakarta.persistence.EntityManager;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CheckoutServiceImplTest {
    private final CartRepository carts = mock(CartRepository.class);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final ProductCatalogClient catalog = mock(ProductCatalogClient.class);
    private final CurrentUserProvider currentUser = mock(CurrentUserProvider.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final CheckoutServiceImpl service = new CheckoutServiceImpl(carts, orders, catalog, currentUser, entityManager);
    private final UUID cartKey = UUID.randomUUID();
    private final Cart cart = new Cart(cartKey, mock(User.class));

    @Test
    void reservesEachPurchasedQuantityBeforeCreatingOrder() throws Exception {
        cart.addItem(new CartItem(42, "Lampada", new BigDecimal("10.00"), "/images/lampada.jpg", 3));
        when(currentUser.currentUserId()).thenReturn(1L);
        when(carts.findActiveByUserForCheckout(1L)).thenReturn(Optional.of(cart));
        when(currentUser.currentUser()).thenReturn(cartUser());
        when(catalog.getProductXml(42L)).thenReturn(availableProductXml(42));
        doAnswer(invocation -> invocation.getArgument(0)).when(carts).save(any(Cart.class));
        when(orders.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            Field id = Order.class.getDeclaredField("id");
            id.setAccessible(true);
            id.set(order, 101L);
            return order;
        });

        var result = service.checkout();

        verify(catalog).reserveStock(List.of(new StockReservation(42, 3)));
        verify(orders).save(any(Order.class));
        assertEquals(1, result.items().size());
        assertEquals(3, result.items().get(0).quantity());
    }

    @Test
    void doesNotCreateOrderWhenInventoryCannotReserveTheRequestedQuantity() {
        cart.addItem(new CartItem(42, "Lampada", new BigDecimal("10.00"), "/images/lampada.jpg", 3));
        when(currentUser.currentUserId()).thenReturn(1L);
        when(carts.findActiveByUserForCheckout(1L)).thenReturn(Optional.of(cart));
        when(catalog.getProductXml(42L)).thenReturn(availableProductXml(42));
        org.mockito.Mockito.doThrow(new IllegalArgumentException("stock insufficiente"))
                .when(catalog).reserveStock(List.of(new StockReservation(42, 3)));

        assertThrows(IllegalArgumentException.class, () -> service.checkout());

        verify(catalog).reserveStock(List.of(new StockReservation(42, 3)));
        verify(orders, never()).save(any(Order.class));
    }

    @Test
    void releasesReservedStockWhenOrderSaveFails() {
        cart.addItem(new CartItem(42, "Lampada", new BigDecimal("10.00"), "/images/lampada.jpg", 3));
        when(currentUser.currentUserId()).thenReturn(1L);
        when(carts.findActiveByUserForCheckout(1L)).thenReturn(Optional.of(cart));
        when(currentUser.currentUser()).thenReturn(cartUser());
        when(catalog.getProductXml(42L)).thenReturn(availableProductXml(42));
        when(orders.save(any(Order.class))).thenThrow(new IllegalStateException("errore DB locale"));

        assertThrows(IllegalStateException.class, () -> service.checkout());

        verify(catalog).reserveStock(List.of(new StockReservation(42, 3)));
        verify(catalog).releaseStock(List.of(new StockReservation(42, 3)));
    }

    private static User cartUser() {
        return mock(User.class);
    }

    private static String availableProductXml(long id) {
        return "<prodotto><id>" + id + "</id><nome>Lampada</nome><prezzo>10.00</prezzo>"
                + "<immagine>/images/lampada.jpg</immagine><disponibilita>Disponibile</disponibilita></prodotto>";
    }
}
