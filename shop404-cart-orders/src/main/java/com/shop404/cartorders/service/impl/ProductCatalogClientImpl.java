package com.shop404.cartorders.service.impl;

import com.shop404.cartorders.dto.request.StockReservation;
import com.shop404.cartorders.dto.response.CatalogImage;
import com.shop404.cartorders.exception.CatalogUnavailableException;
import com.shop404.cartorders.exception.NotFoundException;
import com.shop404.cartorders.service.ProductCatalogClient;
import com.shop404.cartorders.xml.InventoryReservationXml;
import com.shop404.cartorders.xml.JaxbXmlCodec;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Service
public class ProductCatalogClientImpl implements ProductCatalogClient {
    private static final java.util.regex.Pattern IMAGE_NAME =
            java.util.regex.Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,100}\\.(png|jpg|jpeg|gif)");
    private final WebClient client;
    private final String internalToken;

    public ProductCatalogClientImpl(WebClient catalogWebClient,
            @Value("${SHOP404_CATALOG_INTERNAL_TOKEN:}") String internalToken) {
        client = catalogWebClient;
        this.internalToken = internalToken;
    }

    @Override public String getRandomProductsXml(String category, int limit) {
        if (category == null || category.isBlank() || limit < 0)
            throw new IllegalArgumentException("Categoria o limite non valido");
        try {
            return client.get().uri(uri -> {
                var builder = uri.path("/api/products/random").queryParam("category", category);
                if (limit > 0) builder.queryParam("limit", limit);
                return builder.build();
            }).accept(MediaType.APPLICATION_XML).retrieve().bodyToMono(String.class).block(Duration.ofSeconds(8));
        } catch (WebClientResponseException e) {
            if (e.getStatusCode().value() == 400) throw new IllegalArgumentException("Categoria o limite non valido");
            if (e.getStatusCode().value() == 404) throw new NotFoundException("Categoria o catalogo non trovato");
            throw new CatalogUnavailableException("Catalogo non disponibile", e);
        } catch (RuntimeException e) {
            if (e instanceof IllegalArgumentException || e instanceof NotFoundException) throw e;
            throw new CatalogUnavailableException("Catalogo non disponibile", e);
        }
    }

    @Override public String getProductXml(long productId) {
        if (productId < 1) throw new IllegalArgumentException("ID prodotto non valido");
        try {
            return client.get().uri("/api/products/{id}", productId)
                    .accept(MediaType.APPLICATION_XML).retrieve().bodyToMono(String.class).block(Duration.ofSeconds(8));
        } catch (WebClientResponseException e) {
            if (e.getStatusCode().value() == 404) throw new NotFoundException("Prodotto non trovato");
            throw new CatalogUnavailableException("Catalogo non disponibile", e);
        } catch (RuntimeException e) {
            if (e instanceof NotFoundException) throw e;
            throw new CatalogUnavailableException("Catalogo non disponibile", e);
        }
    }

    @Override public String getCategoriesXml() {
        try {
            return client.get().uri("/api/categories").accept(MediaType.APPLICATION_XML)
                    .retrieve().bodyToMono(String.class).block(Duration.ofSeconds(8));
        } catch (RuntimeException e) {
            throw new CatalogUnavailableException("Catalogo non disponibile", e);
        }
    }

    @Override public CatalogImage getImage(String imageName) {
        if (imageName == null || !IMAGE_NAME.matcher(imageName).matches())
            throw new NotFoundException("Immagine non trovata");
        try {
            ResponseEntity<byte[]> response = client.get().uri("/images/{imageName}", imageName)
                    .accept(MediaType.IMAGE_JPEG, MediaType.IMAGE_PNG, MediaType.IMAGE_GIF)
                    .retrieve().toEntity(byte[].class).block(Duration.ofSeconds(8));
            if (response == null || response.getBody() == null)
                throw new NotFoundException("Immagine non trovata");
            MediaType contentType = response.getHeaders().getContentType();
            String type = contentType != null && contentType.getType().equals("image")
                    ? contentType.toString() : "application/octet-stream";
            return new CatalogImage(response.getBody(), type);
        } catch (WebClientResponseException.NotFound e) {
            throw new NotFoundException("Immagine non trovata");
        } catch (RuntimeException e) {
            if (e instanceof NotFoundException) throw e;
            throw new CatalogUnavailableException("Immagine del catalogo non disponibile", e);
        }
    }

    @Override public void reserveStock(List<StockReservation> reservations) {
        postInventory("/api/inventory/reservations", reservations,
                "Checkout bloccato: quantità insufficiente, prodotti non disponibili.");
    }

    @Override public void releaseStock(List<StockReservation> reservations) {
        postInventory("/api/inventory/releases", reservations,
                "Impossibile ripristinare le quantità del catalogo");
    }

    private void postInventory(String path, List<StockReservation> reservations, String conflictMessage) {
        if (internalToken.isBlank()) throw new CatalogUnavailableException("Token interno del catalogo non configurato");
        String xml = JaxbXmlCodec.marshal(new InventoryReservationXml(reservations));
        try {
            client.post().uri(path)
                    .header("X-Shop404-Internal-Token", internalToken)
                    .contentType(MediaType.APPLICATION_XML)
                    .bodyValue(xml)
                    .retrieve().toBodilessEntity().block(Duration.ofSeconds(8));
        } catch (WebClientResponseException e) {
            if (e.getStatusCode().value() == 409) throw new IllegalArgumentException(conflictMessage);
            throw new CatalogUnavailableException("Impossibile aggiornare il magazzino", e);
        } catch (RuntimeException e) {
            if (e instanceof IllegalArgumentException) throw e;
            throw new CatalogUnavailableException("Impossibile aggiornare il magazzino", e);
        }
    }
}
