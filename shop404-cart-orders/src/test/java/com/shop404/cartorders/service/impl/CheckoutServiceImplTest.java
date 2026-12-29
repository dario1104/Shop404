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
import com.shop404.cartorders.exception.PriceChangedException;
import com.shop404.cartorders.repository.CartRepository;
import com.shop404.cartorders.repository.OrderRepository;
import com.shop404.cartorders.service.CurrentUserProvider;
import com.shop404.cartorders.service.ProductCatalogClient;
import jakarta.persistence.EntityManager;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CheckoutServiceImplTest {
    private final CartRepository carts = mock(CartRepository.class);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final ProductCatalogClient catalog = mock(ProductCatalogClient.class);
    private final CurrentUserProvider currentUser = mock(CurrentUserProvider.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final CheckoutServiceImpl service = new CheckoutServiceImpl(carts, orders, catalog, currentUser, entityManager);
    private final Cart cart = new Cart(mock(User.class));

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

        var result = service.checkout(false);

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

        assertThrows(IllegalArgumentException.class, () -> service.checkout(false));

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

        assertThrows(IllegalStateException.class, () -> service.checkout(false));

        verify(catalog).reserveStock(List.of(new StockReservation(42, 3)));
        verify(catalog).releaseStock(List.of(new StockReservation(42, 3)));
    }

    @Test
    void blocksCheckoutWhenPriceChangedSinceLastCartUpdate() {
        cart.addItem(new CartItem(42, "Lampada", new BigDecimal("10.00"), "/images/lampada.jpg", 3));
        when(currentUser.currentUserId()).thenReturn(1L);
        when(carts.findActiveByUserForCheckout(1L)).thenReturn(Optional.of(cart));
        when(catalog.getProductXml(42L)).thenReturn(productXml(42, "12.00"));

        var exception = assertThrows(PriceChangedException.class, () -> service.checkout(false));

        assertEquals(1, exception.getVariazioni().size());
        assertEquals(new BigDecimal("10.00"), exception.getVariazioni().get(0).oldPrice());
        assertEquals(new BigDecimal("12.00"), exception.getVariazioni().get(0).newPrice());
        assertEquals(new BigDecimal("30.00"), exception.getOldTotal());
        assertEquals(new BigDecimal("36.00"), exception.getNewTotal());
        verify(catalog, never()).reserveStock(any());
        verify(orders, never()).save(any(Order.class));
    }

    @Test
    void createsOrderWithNewPricesWhenUserConfirms() throws Exception {
        cart.addItem(new CartItem(42, "Lampada", new BigDecimal("10.00"), "/images/lampada.jpg", 3));
        when(currentUser.currentUserId()).thenReturn(1L);
        when(carts.findActiveByUserForCheckout(1L)).thenReturn(Optional.of(cart));
        when(currentUser.currentUser()).thenReturn(cartUser());
        when(catalog.getProductXml(42L)).thenReturn(productXml(42, "12.00"));
        doAnswer(invocation -> invocation.getArgument(0)).when(carts).save(any(Cart.class));
        when(orders.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            Field id = Order.class.getDeclaredField("id");
            id.setAccessible(true);
            id.set(order, 101L);
            return order;
        });

        var result = service.checkout(true);

        assertEquals(new BigDecimal("36.00"), result.total());
        assertEquals(new BigDecimal("12.00"), result.items().get(0).unitPrice());
        verify(catalog).reserveStock(List.of(new StockReservation(42, 3)));
        verify(orders).save(any(Order.class));
    }

    private static User cartUser() {
        return mock(User.class);
    }

    private static String availableProductXml(long id) {
        return productXml(id, "10.00");
    }

    private static String productXml(long id, String price) {
        return "<prodotto><id>" + id + "</id><nome>Lampada</nome><prezzo>" + price + "</prezzo>"
                + "<immagine>/images/lampada.jpg</immagine><disponibilita>Disponibile</disponibilita></prodotto>";
    }
}
