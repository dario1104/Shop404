package com.shop404.cartorders.service.impl;

import com.shop404.cartorders.dto.response.OrderItemResponse;
import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.dto.request.StockReservation;
import com.shop404.cartorders.entity.Cart;
import com.shop404.cartorders.entity.CartItem;
import com.shop404.cartorders.entity.Order;
import com.shop404.cartorders.entity.OrderItem;
import com.shop404.cartorders.entity.User;
import com.shop404.cartorders.exception.NotFoundException;
import com.shop404.cartorders.exception.PriceChangedException;
import com.shop404.cartorders.repository.CartRepository;
import com.shop404.cartorders.repository.OrderRepository;
import com.shop404.cartorders.service.CheckoutService;
import com.shop404.cartorders.service.CurrentUserProvider;
import com.shop404.cartorders.service.ProductCatalogClient;
import com.shop404.cartorders.xml.CatalogProductReader;
import com.shop404.cartorders.xml.CatalogProductReader.CatalogProduct;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutServiceImpl implements CheckoutService {
    private static final Logger log = LoggerFactory.getLogger(CheckoutServiceImpl.class);
    private final CartRepository carts;
    private final OrderRepository orders;
    private final ProductCatalogClient catalog;
    private final CurrentUserProvider currentUser;
    private final EntityManager entityManager;

    public CheckoutServiceImpl(CartRepository carts, OrderRepository orders, ProductCatalogClient catalog,
                               CurrentUserProvider currentUser, EntityManager entityManager) {
        this.carts = carts;
        this.orders = orders;
        this.catalog = catalog;
        this.currentUser = currentUser;
        this.entityManager = entityManager;
    }

    @Transactional
    @Override public OrderResponse checkout(boolean accettaModifichePrezzo) {
        Cart cart = carts.findActiveByUserForCheckout(currentUser.currentUserId()).orElseThrow(() -> new NotFoundException("Carrello non trovato"));
        if (cart.getItems().isEmpty()) throw new IllegalArgumentException("Il carrello è vuoto");

        var unavailable = new ArrayList<Long>();
        var priceChanges = new ArrayList<PriceChangedException.Variazione>();
        BigDecimal oldTotal = BigDecimal.ZERO;
        for (CartItem item : cart.getItems()) {
            oldTotal = oldTotal.add(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            try {
                CatalogProduct current = CatalogProductReader.read(catalog.getProductXml(item.getProductId()), item.getProductId());
                if (!current.available()) unavailable.add(item.getProductId());
                else {
                    if (item.getUnitPrice().compareTo(current.price()) != 0)
                        priceChanges.add(new PriceChangedException.Variazione(item.getProductId(), current.name(),
                                item.getUnitPrice(), current.price(), item.getQuantity()));
                    item.refreshSnapshot(current.name(), current.price(), current.image());
                }
            } catch (NotFoundException e) {
                unavailable.add(item.getProductId());
            }
        }
        if (!unavailable.isEmpty()) {
            String ids = unavailable.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(", "));
            throw new IllegalArgumentException("Checkout bloccato: prodotti non disponibili (" + ids
                    + "). Rimuovili dal carrello o riprova dopo la riattivazione.");
        }
        if (!priceChanges.isEmpty() && !accettaModifichePrezzo) {
            // Il rollback della transazione annulla anche il refresh degli snapshot:
            // i prezzi salvati restano quelli dell'ultimo caricamento del carrello.
            BigDecimal newTotal = cart.getItems().stream()
                    .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            throw new PriceChangedException(priceChanges, oldTotal, newTotal);
        }

        List<StockReservation> reserved = cart.getItems().stream()
                .map(item -> new StockReservation(item.getProductId(), item.getQuantity()))
                .toList();
        catalog.reserveStock(reserved);

        // Lo stock è già stato decrementato in un database separato: se il salvataggio
        // locale fallisce, compensazione best-effort prima del rollback della transazione JPA.
        try {
            User user = currentUser.currentUser();
            BigDecimal total = cart.getItems().stream()
                    .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            Order order = new Order(cart.getId(), total, user);
            for (CartItem item : cart.getItems()) {
                order.addItem(new OrderItem(item.getProductId(), item.getProductName(), item.getUnitPrice(),
                        item.getImage(), item.getQuantity()));
            }
            Order saved = orders.save(order);
            entityManager.refresh(saved);
            cart.getItems().clear();
            cart.setStatus("CHECKED_OUT");
            carts.save(cart);
            carts.save(new Cart(user));
            return map(saved);
        } catch (RuntimeException | Error e) {
            try {
                catalog.releaseStock(reserved);
            } catch (RuntimeException releaseError) {
                log.error("Compensazione dello stock non riuscita per il carrello {}", cart.getId(), releaseError);
                e.addSuppressed(releaseError);
            }
            throw e;
        }
    }

    private OrderResponse map(Order order) {
        var items = order.getItems().stream().map(item -> new OrderItemResponse(item.getProductId(),
                item.getProductName(), item.getUnitPrice(), item.getImage(), item.getQuantity(), item.getLineTotal())).toList();
        return new OrderResponse(order.getId(), order.getCreatedAt(), order.getStatus(), order.getTotal(), items);
    }
}
