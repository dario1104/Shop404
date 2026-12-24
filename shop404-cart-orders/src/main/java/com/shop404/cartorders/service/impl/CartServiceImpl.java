package com.shop404.cartorders.service.impl;

import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.dto.request.UpdateCartItemRequest;
import com.shop404.cartorders.dto.response.CartItemResponse;
import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.entity.Cart;
import com.shop404.cartorders.entity.CartItem;
import com.shop404.cartorders.exception.CatalogUnavailableException;
import com.shop404.cartorders.exception.NotFoundException;
import com.shop404.cartorders.repository.CartRepository;
import com.shop404.cartorders.repository.UserRepository;
import com.shop404.cartorders.service.CartService;
import com.shop404.cartorders.service.ProductCatalogClient;
import com.shop404.cartorders.xml.CatalogProductXml;
import com.shop404.cartorders.xml.CatalogProductXmlReader;
import jakarta.xml.bind.JAXBException;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartServiceImpl implements CartService {
    private static final long SINGLE_USER_ID = 1L;
    private final CartRepository carts;
    private final ProductCatalogClient catalog;
    private final UserRepository users;

    public CartServiceImpl(CartRepository carts, ProductCatalogClient catalog, UserRepository users) {
        this.carts = carts;
        this.catalog = catalog;
        this.users = users;
    }

    /**
     * Restituisce il carrello attivo per la chiave richiesta. Se la chiave identifica un
     * carrello non più attivo (ad esempio già chiuso al checkout) viene creato un nuovo
     * carrello con una chiave diversa, per rispettare il vincolo di unicità su anonymous_key.
     */
    private Cart activeCart(UUID key) {
        if (key == null) throw new IllegalArgumentException("Identificativo carrello non valido");
        return carts.findActiveByKey(key).orElseGet(() -> {
            UUID newKey = carts.countByAnonymousKey(key) > 0 ? UUID.randomUUID() : key;
            return carts.save(new Cart(newKey, users.getReferenceById(SINGLE_USER_ID)));
        });
    }

    @Transactional @Override
    public CartResponse getActiveCart(UUID key) {
        if (key == null) throw new IllegalArgumentException("Identificativo carrello non valido");
        return map(activeCart(key), true);
    }

    @Transactional @Override
    public CartResponse addItem(UUID key, AddCartItemRequest req) {
        if (req == null || req.productId() == null || req.productId() < 1 || req.quantity() == null || req.quantity() < 1)
            throw new IllegalArgumentException("Prodotto e quantità positiva obbligatori");
        Product product = parseProduct(catalog.getProductXml(req.productId()), req.productId());
        if (!product.available()) throw new IllegalArgumentException("Prodotto non disponibile: non è stato aggiunto al carrello");
        Cart cart = activeCart(key);
        CartItem item = cart.getItems().stream().filter(i -> i.getProductId().equals(req.productId())).findFirst().orElse(null);
        long requestedQuantity = item == null ? req.quantity() : (long) item.getQuantity() + req.quantity();
        if (requestedQuantity > product.stockQuantity())
            throw new IllegalArgumentException("Quantità richiesta superiore alla disponibilità (" + product.stockQuantity() + " disponibili)");
        if (item == null) cart.addItem(new CartItem(product.id(), product.name(), product.price(), product.image(), req.quantity()));
        else {
            if (requestedQuantity > Integer.MAX_VALUE) throw new IllegalArgumentException("Quantità non valida");
            item.setQuantity((int) requestedQuantity);
        }
        return map(carts.save(cart), true);
    }

    @Transactional @Override
    public CartResponse updateItem(UUID key, long productId, UpdateCartItemRequest req) {
        if (req == null || req.quantity() == null || req.quantity() < 1)
            throw new IllegalArgumentException("La quantità deve essere almeno 1");
        Product product = parseProduct(catalog.getProductXml(productId), productId);
        if (!product.available()) throw new IllegalArgumentException("Prodotto non disponibile: quantità non aggiornata");
        if (req.quantity() > product.stockQuantity())
            throw new IllegalArgumentException("Quantità richiesta superiore alla disponibilità (" + product.stockQuantity() + " disponibili)");
        Cart cart = activeCart(key);
        CartItem item = cart.getItems().stream().filter(x -> x.getProductId() == productId).findFirst()
                .orElseThrow(() -> new NotFoundException("Prodotto non presente nel carrello"));
        item.refreshSnapshot(product.name(), product.price(), product.image());
        item.setQuantity(req.quantity());
        return map(carts.save(cart), true);
    }

    @Transactional @Override
    public UUID removeItem(UUID key, long productId) {
        Cart cart = activeCart(key);
        CartItem item = cart.getItems().stream().filter(x -> x.getProductId() == productId).findFirst()
                .orElseThrow(() -> new NotFoundException("Prodotto non presente nel carrello"));
        cart.removeItem(item);
        return carts.save(cart).getAnonymousKey();
    }

    private CartResponse map(Cart cart, boolean refresh) {
        var items = cart.getItems().stream().map(item -> {
            boolean available = false;
            if (refresh) {
                try {
                    Product product = parseProduct(catalog.getProductXml(item.getProductId()), item.getProductId());
                    item.refreshSnapshot(product.name(), product.price(), product.image());
                    available = product.available();
                } catch (NotFoundException ignored) {
                    available = false;
                }
            }
            return new CartItemResponse(item.getProductId(), item.getProductName(), item.getUnitPrice(),
                    item.getImage(), item.getQuantity(),
                    item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())), available);
        }).toList();
        BigDecimal total = items.stream().map(CartItemResponse::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(cart.getAnonymousKey(), items, total);
    }

    private Product parseProduct(String xml, long id) {
        try {
            CatalogProductXml product = CatalogProductXmlReader.findProduct(xml, id);
            if (product == null) throw new NotFoundException("Prodotto non trovato");
            long productId = Long.parseLong(required(product.getId()));
            return new Product(productId, required(product.getName()),
                    new BigDecimal(required(product.getPrice())), required(product.getImage()),
                    "Disponibile".equalsIgnoreCase(required(product.getAvailability())),
                    product.getStockQuantity());
        } catch (NotFoundException e) {
            throw e;
        } catch (JAXBException | IllegalArgumentException | NullPointerException e) {
            throw new CatalogUnavailableException("Risposta XML del catalogo non valida", e);
        }
    }

    private static String required(String value) {
        if (value == null) throw new IllegalArgumentException("Campo XML obbligatorio mancante");
        return value;
    }

    private record Product(long id, String name, BigDecimal price, String image, boolean available, int stockQuantity) { }
}
