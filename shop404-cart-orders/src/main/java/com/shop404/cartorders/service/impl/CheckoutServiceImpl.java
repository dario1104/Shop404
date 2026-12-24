package com.shop404.cartorders.service.impl;

import com.shop404.cartorders.dto.response.OrderItemResponse;
import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.dto.request.StockReservation;
import com.shop404.cartorders.entity.Cart;
import com.shop404.cartorders.entity.CartItem;
import com.shop404.cartorders.entity.Order;
import com.shop404.cartorders.entity.OrderItem;
import com.shop404.cartorders.entity.User;
import com.shop404.cartorders.exception.CatalogUnavailableException;
import com.shop404.cartorders.exception.NotFoundException;
import com.shop404.cartorders.repository.CartRepository;
import com.shop404.cartorders.repository.OrderRepository;
import com.shop404.cartorders.repository.UserRepository;
import com.shop404.cartorders.service.CheckoutService;
import com.shop404.cartorders.service.ProductCatalogClient;
import com.shop404.cartorders.xml.CatalogProductXml;
import com.shop404.cartorders.xml.CatalogProductXmlReader;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutServiceImpl implements CheckoutService {
    private static final Logger log = LoggerFactory.getLogger(CheckoutServiceImpl.class);
    private static final long SINGLE_USER_ID = 1L;
    private final CartRepository carts;
    private final OrderRepository orders;
    private final UserRepository users;
    private final ProductCatalogClient catalog;
    @PersistenceContext private EntityManager entityManager;

    public CheckoutServiceImpl(CartRepository carts, OrderRepository orders, UserRepository users,
                               ProductCatalogClient catalog) {
        this.carts = carts;
        this.orders = orders;
        this.users = users;
        this.catalog = catalog;
    }

    @Transactional
    @Override public OrderResponse checkout(UUID key, UUID nextKey) {
        if (key == null || nextKey == null || key.equals(nextKey)) throw new IllegalArgumentException("Identificativo carrello non valido");
        Cart cart = carts.findActiveByKeyForCheckout(key).orElseThrow(() -> new NotFoundException("Carrello non trovato"));
        if (cart.getItems().isEmpty()) throw new IllegalArgumentException("Il carrello è vuoto");

        var unavailable = new ArrayList<Long>();
        for (CartItem item : cart.getItems()) {
            try {
                ProductSnapshot current = readProduct(catalog.getProductXml(item.getProductId()), item.getProductId());
                if (!current.available()) unavailable.add(item.getProductId());
                else item.refreshSnapshot(current.name(), current.price(), current.image());
            } catch (NotFoundException e) {
                unavailable.add(item.getProductId());
            }
        }
        if (!unavailable.isEmpty()) {
            String ids = unavailable.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(", "));
            throw new IllegalArgumentException("Checkout bloccato: prodotti non disponibili (" + ids
                    + "). Rimuovili dal carrello o riprova dopo la riattivazione.");
        }

        List<StockReservation> reserved = cart.getItems().stream()
                .map(item -> new StockReservation(item.getProductId(), item.getQuantity()))
                .toList();
        catalog.reserveStock(reserved);

        // Lo stock è già stato decrementato in un database separato: se il salvataggio
        // locale fallisce, compensazione best-effort prima del rollback della transazione JPA.
        try {
            User user = users.getReferenceById(SINGLE_USER_ID);
            BigDecimal total = cart.getItems().stream()
                    .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            Order order = new Order(key, total, user);
            for (CartItem item : cart.getItems()) {
                order.addItem(new OrderItem(item.getProductId(), item.getProductName(), item.getUnitPrice(),
                        item.getImage(), item.getQuantity()));
            }
            Order saved = orders.save(order);
            if (entityManager != null) entityManager.refresh(saved);
            cart.getItems().clear();
            cart.setStatus("CHECKED_OUT");
            carts.save(cart);
            carts.save(new Cart(nextKey, user));
            return map(saved);
        } catch (RuntimeException | Error e) {
            try {
                catalog.releaseStock(reserved);
            } catch (RuntimeException releaseError) {
                log.error("Compensazione dello stock non riuscita per il carrello {}", key, releaseError);
                e.addSuppressed(releaseError);
            }
            throw e;
        }
    }

    private ProductSnapshot readProduct(String xml, long expectedId) {
        try {
            CatalogProductXml product = CatalogProductXmlReader.findProduct(xml, expectedId);
            if (product == null) throw new IllegalArgumentException("Prodotto non trovato nel catalogo");
            long id = Long.parseLong(required(product.getId()));
            if (id != expectedId) throw new IllegalArgumentException("ID prodotto non coerente");
            String availability = required(product.getAvailability());
            return new ProductSnapshot(required(product.getName()),
                    new BigDecimal(required(product.getPrice())),
                    required(product.getImage()), "Disponibile".equalsIgnoreCase(availability));
        } catch (Exception e) {
            throw new CatalogUnavailableException("Risposta XML del catalogo non valida", e);
        }
    }

    private static String required(String value) {
        if (value == null) throw new IllegalArgumentException("Campo XML obbligatorio mancante");
        return value;
    }

    private OrderResponse map(Order order) {
        var items = order.getItems().stream().map(item -> new OrderItemResponse(item.getProductId(),
                item.getProductName(), item.getUnitPrice(), item.getImage(), item.getQuantity(), item.getLineTotal())).toList();
        return new OrderResponse(order.getId(), order.getAnonymousKey(), order.getCreatedAt(), order.getStatus(),
                order.getTotal(), items);
    }

    private record ProductSnapshot(String name, BigDecimal price, String image, boolean available) { }
}
