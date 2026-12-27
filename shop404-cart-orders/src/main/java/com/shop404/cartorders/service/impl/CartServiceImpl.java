package com.shop404.cartorders.service.impl;

import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.dto.request.UpdateCartItemRequest;
import com.shop404.cartorders.dto.response.CartItemResponse;
import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.entity.Cart;
import com.shop404.cartorders.entity.CartItem;
import com.shop404.cartorders.exception.NotFoundException;
import com.shop404.cartorders.repository.CartRepository;
import com.shop404.cartorders.service.CartService;
import com.shop404.cartorders.service.CurrentUserProvider;
import com.shop404.cartorders.service.ProductCatalogClient;
import com.shop404.cartorders.xml.CatalogProductReader;
import com.shop404.cartorders.xml.CatalogProductReader.CatalogProduct;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartServiceImpl implements CartService {
    private final CartRepository carts;
    private final ProductCatalogClient catalog;
    private final CurrentUserProvider currentUser;

    public CartServiceImpl(CartRepository carts, ProductCatalogClient catalog, CurrentUserProvider currentUser) {
        this.carts = carts;
        this.catalog = catalog;
        this.currentUser = currentUser;
    }

    /**
     * Restituisce il carrello attivo dell'utente corrente. Se non esiste viene creato un nuovo
     * carrello con una chiave generata lato server.
     */
    private Cart activeCart() {
        return carts.findActiveByUser(currentUser.currentUserId()).orElseGet(() ->
                carts.save(new Cart(UUID.randomUUID(), currentUser.currentUser())));
    }

    @Transactional @Override
    public CartResponse getActiveCart() {
        return map(activeCart());
    }

    @Transactional @Override
    public CartResponse addItem(AddCartItemRequest req) {
        if (req == null || req.productId() == null || req.productId() < 1 || req.quantity() == null || req.quantity() < 1)
            throw new IllegalArgumentException("Prodotto e quantità positiva obbligatori");
        CatalogProduct product = CatalogProductReader.read(catalog.getProductXml(req.productId()), req.productId());
        if (!product.available()) throw new IllegalArgumentException("Prodotto non disponibile: non è stato aggiunto al carrello");
        Cart cart = activeCart();
        CartItem item = cart.getItems().stream().filter(i -> i.getProductId().equals(req.productId())).findFirst().orElse(null);
        long requestedQuantity = item == null ? req.quantity() : (long) item.getQuantity() + req.quantity();
        if (requestedQuantity > product.stockQuantity())
            throw new IllegalArgumentException("Quantità richiesta superiore alla disponibilità (" + product.stockQuantity() + " disponibili)");
        if (item == null) cart.addItem(new CartItem(product.id(), product.name(), product.price(), product.image(), req.quantity()));
        else {
            if (requestedQuantity > Integer.MAX_VALUE) throw new IllegalArgumentException("Quantità non valida");
            item.setQuantity((int) requestedQuantity);
        }
        return map(carts.save(cart));
    }

    @Transactional @Override
    public CartResponse updateItem(long productId, UpdateCartItemRequest req) {
        if (req == null || req.quantity() == null || req.quantity() < 1)
            throw new IllegalArgumentException("La quantità deve essere almeno 1");
        CatalogProduct product = CatalogProductReader.read(catalog.getProductXml(productId), productId);
        if (!product.available()) throw new IllegalArgumentException("Prodotto non disponibile: quantità non aggiornata");
        if (req.quantity() > product.stockQuantity())
            throw new IllegalArgumentException("Quantità richiesta superiore alla disponibilità (" + product.stockQuantity() + " disponibili)");
        Cart cart = activeCart();
        CartItem item = cart.getItems().stream().filter(x -> x.getProductId() == productId).findFirst()
                .orElseThrow(() -> new NotFoundException("Prodotto non presente nel carrello"));
        item.refreshSnapshot(product.name(), product.price(), product.image());
        item.setQuantity(req.quantity());
        return map(carts.save(cart));
    }

    @Transactional @Override
    public void removeItem(long productId) {
        Cart cart = activeCart();
        CartItem item = cart.getItems().stream().filter(x -> x.getProductId() == productId).findFirst()
                .orElseThrow(() -> new NotFoundException("Prodotto non presente nel carrello"));
        cart.removeItem(item);
        carts.save(cart);
    }

    private CartResponse map(Cart cart) {
        var items = cart.getItems().stream().map(item -> {
            boolean available = false;
            try {
                CatalogProduct product = CatalogProductReader.read(catalog.getProductXml(item.getProductId()), item.getProductId());
                item.refreshSnapshot(product.name(), product.price(), product.image());
                available = product.available();
            } catch (NotFoundException ignored) {
                available = false;
            }
            return new CartItemResponse(item.getProductId(), item.getProductName(), item.getUnitPrice(),
                    item.getImage(), item.getQuantity(),
                    item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())), available);
        }).toList();
        BigDecimal total = items.stream().map(CartItemResponse::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(items, total);
    }
}
