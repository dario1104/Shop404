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

    private Cart activeCart() {
        return carts.findActiveByUserId(SINGLE_USER_ID)
                .orElseGet(() -> carts.save(new Cart(users.getReferenceById(SINGLE_USER_ID))));
    }

    @Transactional
    @Override
    public CartResponse getActiveCart() {
        return map(activeCart(), true);
    }

    @Transactional
    @Override
    public CartResponse addItem(AddCartItemRequest req) {
        if (req == null || req.productId() == null || req.productId() < 1
                || req.quantity() == null || req.quantity() < 1) {
            throw new IllegalArgumentException("Prodotto e quantità positiva obbligatori");
        }
        Product product = parseProduct(catalog.getProductXml(req.productId()), req.productId());
        if (!product.available()) {
            throw new IllegalArgumentException("Prodotto non disponibile: non è stato aggiunto al carrello");
        }
        Cart cart = activeCart();
        CartItem item = cart.getItems().stream()
                .filter(i -> i.getProductId().equals(req.productId())).findFirst().orElse(null);
        if (item == null) {
            cart.addItem(new CartItem(product.id(), product.name(), product.price(), product.image(), req.quantity()));
        } else {
            long newQuantity = (long) item.getQuantity() + req.quantity();
            if (newQuantity > Integer.MAX_VALUE) throw new IllegalArgumentException("Quantità non valida");
            item.setQuantity((int) newQuantity);
        }
        return map(carts.save(cart), true);
    }

    @Transactional
    @Override
    public CartResponse updateItem(long productId, UpdateCartItemRequest req) {
        if (req == null || req.quantity() == null || req.quantity() < 1) {
            throw new IllegalArgumentException("La quantità deve essere almeno 1");
        }
        Cart cart = activeCart();
        CartItem item = cart.getItems().stream().filter(x -> x.getProductId() == productId).findFirst()
                .orElseThrow(() -> new NotFoundException("Prodotto non presente nel carrello"));
        item.setQuantity(req.quantity());
        return map(carts.save(cart), true);
    }

    @Transactional
    @Override
    public void removeItem(long productId) {
        Cart cart = activeCart();
        CartItem item = cart.getItems().stream().filter(x -> x.getProductId() == productId).findFirst()
                .orElseThrow(() -> new NotFoundException("Prodotto non presente nel carrello"));
        cart.removeItem(item);
        carts.save(cart);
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
        return new CartResponse(items, total);
    }

    private Product parseProduct(String xml, long id) {
        try {
            CatalogProductXml product = CatalogProductXmlReader.findProduct(xml, id);
            if (product == null) throw new NotFoundException("Prodotto non trovato");
            long productId = Long.parseLong(required(product.getId()));
            return new Product(productId, required(product.getName()),
                    new BigDecimal(required(product.getPrice())), required(product.getImage()),
                    "Disponibile".equalsIgnoreCase(required(product.getAvailability())));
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

    private record Product(long id, String name, BigDecimal price, String image, boolean available) {}
}
