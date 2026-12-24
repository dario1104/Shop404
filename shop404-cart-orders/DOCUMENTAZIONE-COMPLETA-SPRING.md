# Documentazione Completa — Backend Spring Boot (shop404-cart-orders)

Documento integrals: per ogni funzionalità, per ogni file, il **codice completo** seguito dalla **spiegazione dei metodi** del file. Flusso: Frontend → Controller → Service → Repository → Entity → Database.

---

## Architettura generale

```
FRONTEND (HTML/JS)  →  CONTROLLER (REST)  →  SERVICE  →  REPOSITORY (JPA)  →  ENTITY  →  DATABASE MySQL
                                                                                     +
                                                                          CATALOG CLIENT (HTTP → Jakarta)
```

---

## Configurazione

### `src/main/resources/application.properties`

#### `application.properties`

```properties
﻿spring.application.name=shop404-cart-orders
server.port=8080
shop404.frontend.origin=http://localhost:8080

spring.datasource.url=${SHOP404_ORDERS_DB_URL:jdbc:mysql://127.0.0.1:3306/shop404_cart_orders?connectionTimeZone=Europe/Rome}
spring.datasource.username=${SHOP404_ORDERS_DB_USER:shop404_orders_app}
spring.datasource.password=${SHOP404_ORDERS_DB_PASSWORD}
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

spring.jpa.hibernate.ddl-auto=validate
spring.jpa.open-in-view=false
spring.jpa.show-sql=false
spring.sql.init.mode=always
spring.sql.init.encoding=UTF-8

catalog.base-url=${SHOP404_CATALOG_BASE_URL:http://127.0.0.1:8081/shop404-product-catalog}
catalog.connect-timeout=3s
catalog.read-timeout=5s

```

**Spiegazione:** Configurazione dell'application Spring Boot: porta 8080, datasource MySQL (URL, utente, password da variabile d'ambiente), JPA (ddl-auto=validate, open-in-view=false), init SQL sempre eseguito, URL del servizio catalogo per il client HTTP, timeout di connessione/lettura.

#### `schema.sql`

```sql
CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(254) NULL,
    password_hash VARCHAR(255) NULL,
    display_name VARCHAR(120) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Unico utente provvisorio: nessuna email e nessuna password.
-- INSERT IGNORE non sovrascrive mai credenziali di account reali nei rilasci futuri.
INSERT IGNORE INTO users (id, email, password_hash, display_name, active)
VALUES (1, NULL, NULL, 'User 1', TRUE);

CREATE TABLE IF NOT EXISTS carts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    anonymous_key CHAR(36) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_carts_anonymous_key UNIQUE (anonymous_key),
    CONSTRAINT fk_carts_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS cart_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    cart_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    unit_price DECIMAL(12,2) NOT NULL,
    image VARCHAR(255) NULL,
    quantity INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_cart_items_cart FOREIGN KEY (cart_id) REFERENCES carts(id) ON DELETE CASCADE,
    CONSTRAINT chk_cart_qty CHECK (quantity >= 1),
    CONSTRAINT chk_cart_price CHECK (unit_price >= 0),
    CONSTRAINT uq_cart_product UNIQUE (cart_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    anonymous_key CHAR(36) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(30) NOT NULL DEFAULT 'CONFIRMED',
    total DECIMAL(12,2) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT chk_order_total CHECK (total >= 0),
    INDEX idx_orders_created_at (created_at),
    INDEX idx_orders_user (user_id),
    INDEX idx_orders_anon (anonymous_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    unit_price DECIMAL(12,2) NOT NULL,
    image VARCHAR(255) NULL,
    quantity INT NOT NULL,
    line_total DECIMAL(12,2) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT chk_order_qty CHECK (quantity >= 1),
    CONSTRAINT chk_order_item_price CHECK (unit_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

```

**Spiegazione:** Script SQL di creazione dello schema del database `shop404_cart_orders`: tabelle `users`, `carts`, `cart_items`, `orders`, `order_items` con chiavi primarie, foreign key e vincoli di unicità.

---

## Funzionalità 1: Visualizzazione Catalogo (proxy)

Flusso: frontend → CatalogProxyController → ProductCatalogClient → HTTP verso servizio catalogo Jakarta (8081).

#### `CatalogProxyController.java`

```java
package com.shop404.cartorders.controller;

import com.shop404.cartorders.service.ProductCatalogClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalog")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}")
public class CatalogProxyController {
    private final ProductCatalogClient productCatalogClient;

    public CatalogProxyController(ProductCatalogClient productCatalogClient) {
        this.productCatalogClient = productCatalogClient;
    }

    @GetMapping(value = "/products/random", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> products(@RequestParam String category,
                                           @RequestParam(defaultValue = "0") int limit) {
        if (limit < 0) throw new IllegalArgumentException("limit non può essere negativo");
        return XmlResponses.ok(productCatalogClient.getRandomProductsXml(category, limit));
    }

    @GetMapping(value = "/products/{productId}", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> product(@PathVariable long productId) {
        return XmlResponses.ok(productCatalogClient.getProductXml(productId));
    }

    @GetMapping(value = "/categories", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> categories() {
        return XmlResponses.ok(productCatalogClient.getCategoriesXml());
    }
}
```

**Spiegazione metodi:** `products()` (GET /products/random): valida limit ≥ 0 e forwarda al client catalogo. `product()` (GET /products/{id}): forwarda dettaglio prodotto. `categories()` (GET /categories): forwarda elenco categorie. `xml()`: helper che costruisce risposta 200 XML UTF-8.

#### `CatalogClientConfig.java`

```java
package com.shop404.cartorders.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

@Configuration
public class CatalogClientConfig {
    @Bean WebClient catalogWebClient(@Value("${catalog.base-url}") String baseUrl,
            @Value("${catalog.connect-timeout:3s}") Duration connectTimeout,
            @Value("${catalog.read-timeout:5s}") Duration readTimeout) {
        HttpClient client = HttpClient.create().option(io.netty.channel.ChannelOption.CONNECT_TIMEOUT_MILLIS,
                Math.toIntExact(connectTimeout.toMillis())).responseTimeout(readTimeout);
        return WebClient.builder().baseUrl(baseUrl).clientConnector(new ReactorClientHttpConnector(client)).build();
    }
}

```

**Spiegazione:** Configura il bean `WebClient` per comunicare con il servizio catalogo: legge `catalog.base-url` dalla configurazione, imposta connector HTTP reattivo con timeout di connessione e lettura.

#### `ProductCatalogClientImpl.java`

```java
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

```

**Spiegazione metodi:** `getRandomProductsXml()`: GET verso /api/products/random con category/limit, gestisce errori 400/404/503. `getProductXml()`: GET verso /api/products/{id}. `getCategoriesXml()`: GET verso /api/categories. `getImage()`: proxy immagine con validazione nome file regex. `reserveStock()`/`releaseStock()`: chiamano `postInventory()` che fa POST con header token interno verso /api/inventory/reservations o /releases; 409 → IllegalArgumentException, altri errori → CatalogUnavailableException.

---

## Funzionalità 2: Gestione Carrello

Flusso: frontend → CartController → CartServiceImpl → CartRepository → Cart/CartItem → DB. Per dettagli prodotto il service chiama il catalogo via ProductCatalogClient.

#### `carrello.js (frontend)`

```javascript
var articoliCarrello = [];

$(document).ready(function () {
  caricaCarrello();
});

function caricaCarrello() {
  $.ajax({ url: cartApiBaseUrl, dataType: 'xml', headers: { 'X-Cart-Id': getCartId() } }).done(function (xml) {
    articoliCarrello = [];

    $(xml).find('carrello > elemento').each(function () {
      var elemento = $(this);

      articoliCarrello.push({
        id: elemento.find('idProdotto').text(),
        nome: elemento.find('nome').text(),
        prezzo: parseFloat(elemento.find('prezzoUnitario').text()),
        quantita: parseInt(elemento.find('quantita').text(), 10),
        immagine: elemento.find('immagine').text(),
        disponibile: elemento.find('disponibile').text() !== 'false'
      });
    });

    mostraCarrello();
  }).fail(function () {
    articoliCarrello = [];
    $('#avviso-disponibilita').remove();
    $('#checkout').prop('disabled', true);
    $('#checkout-panel').prop('hidden', true);
    mostraNotificaCarrello('Il carrello non è disponibile. Riprova tra poco.', true);
    $('#contenuto-carrello').addClass('stato-carrello-vuoto').text('Carrello temporaneamente non disponibile. Riprova tra poco.');
    $('#totale-carrello').empty().hide();
  });
}

function mostraCarrello() {
  var contenitore = $('#contenuto-carrello');

  contenitore.empty();

  if (articoliCarrello.length === 0) {
    contenitore.addClass('stato-carrello-vuoto').text('Il tuo carrello è vuoto');
    $('#checkout-panel').prop('hidden', true);
    $('#totale-carrello').empty().hide();
    $('#checkout').prop('disabled', true);
    return;
  }

  contenitore.removeClass('stato-carrello-vuoto');
  $('#checkout-panel').prop('hidden', false);
  $('#totale-carrello').show();
  var articoliNonDisponibili = articoliCarrello.filter(function (articolo) { return !articolo.disponibile; });
  $('#checkout').prop('disabled', articoliNonDisponibili.length > 0);
  $('#avviso-disponibilita').remove();
  if (articoliNonDisponibili.length > 0) {
    $('<p>').attr('id', 'avviso-disponibilita').attr('role', 'alert').addClass('stato').text('Alcuni prodotti non sono disponibili. Rimuovili dal carrello per procedere; puoi riprovare dopo una loro riattivazione.').prependTo(contenitore);
    $('#checkout-messaggio').removeClass('checkout-messaggio-errore')
      .text('Rimuovi i prodotti non disponibili per poter confermare l’ordine.')
      .prop('hidden', false);
  } else {
    $('#checkout-messaggio').empty().prop('hidden', true).removeClass('checkout-messaggio-errore');
  }

  var tabella = $('<table>').addClass('tabella-carrello');
  var intestazione = $('<thead>').appendTo(tabella);
  var rigaIntestazione = $('<tr>').appendTo(intestazione);

  $('<th>').text('Prodotto').appendTo(rigaIntestazione);
  $('<th>').text('Prezzo unitario').appendTo(rigaIntestazione);
  $('<th>').text('Quantità').appendTo(rigaIntestazione);
  $('<th>').text('Subtotale').appendTo(rigaIntestazione);
  $('<th>').text('Azioni').appendTo(rigaIntestazione);

  var corpo = $('<tbody>').appendTo(tabella);

  $.each(articoliCarrello, function (indice, articolo) {
    corpo.append(creaRigaArticolo(articolo));
  });

  tabella.appendTo(contenitore);
  aggiornaTotale();
}

function creaRigaArticolo(articolo) {
  var riga = $('<tr>').attr('data-id', articolo.id);
  if (!articolo.disponibile) riga.addClass('prodotto-non-disponibile');
  var cellaProdotto = $('<td>').appendTo(riga);
  var contenutoProdotto = $('<div>').addClass('cella-prodotto').appendTo(cellaProdotto);

  var immagineProdotto = immagineUrl(articolo.immagine);
  $('<img>')
    .attr('src', immagineProdotto)
    .attr('alt', articolo.nome)
    .addClass('miniatura')
    .appendTo(contenutoProdotto);

  $('<span>').text(articolo.nome).appendTo(contenutoProdotto);
  if (!articolo.disponibile) $('<strong>').addClass('badge-non-disponibile').text('Non disponibile').appendTo(contenutoProdotto);
  $('<td>').text(formattaPrezzo(articolo.prezzo)).appendTo(riga);

  var cellaQuantita = $('<td>').appendTo(riga);
  var controlliQuantita = $('<div>').addClass('controlli-quantita').appendTo(cellaQuantita);
  $('<span>').addClass('feedback-azione').attr('role', 'status').appendTo(cellaQuantita);
  var campoQuantita = $('<input>')
    .attr('type', 'number')
    .attr('min', '1')
    .attr('step', '1')
    .addClass('campo-quantita')
    .val(articolo.quantita)
    .appendTo(controlliQuantita);

  function cambiaValoreInAttesa(delta) {
    var valore = Number(campoQuantita.val());

    if (!Number.isInteger(valore) || valore < 1) {
      valore = articolo.quantita;
    }

    var nuovaQuantita = Math.max(1, valore + delta);
    campoQuantita.val(nuovaQuantita);
    applicaQuantita(nuovaQuantita);
  }

  function applicaQuantita(nuovaQuantita) {
    if (!Number.isInteger(nuovaQuantita) || nuovaQuantita < 1) {
      campoQuantita.val(articolo.quantita);
      riga.find('.feedback-azione').addClass('feedback-azione-errore').text('Inserisci una quantità maggiore di zero.');
      return false;
    }

    riga.find('.feedback-azione').empty().removeClass('feedback-azione-errore');
    articolo.quantita = nuovaQuantita;
    campoQuantita.val(nuovaQuantita);
    riga.find('.subtotale').text(formattaPrezzo(articolo.prezzo * articolo.quantita));
    aggiornaTotale();
    aggiornamentoCarrello(articolo, nuovaQuantita);
    return true;
  }

  $('<button>')
    .attr('type', 'button')
    .attr('aria-label', 'Diminuisci quantità')
    .addClass('pulsante-quantita')
    .text('−')
    .on('click', function () {
      cambiaValoreInAttesa(-1);
    })
    .prependTo(controlliQuantita);

  $('<button>')
    .attr('type', 'button')
    .attr('aria-label', 'Aumenta quantità')
    .addClass('pulsante-quantita')
    .text('+')
    .on('click', function () {
      cambiaValoreInAttesa(1);
    })
    .appendTo(controlliQuantita);

  $('<button>')
    .attr('type', 'button')
    .addClass('pulsante pulsante-secondario pulsante-aggiorna-quantita')
    .text('Aggiorna quantità')
    .on('click', function () {
      applicaQuantita(Number(campoQuantita.val()));
    })
    .appendTo(controlliQuantita);

  $('<td>')
    .addClass('subtotale')
    .text(formattaPrezzo(articolo.prezzo * articolo.quantita))
    .appendTo(riga);

  var cellaAzioni = $('<td>').appendTo(riga);

  $('<button>')
    .attr('type', 'button')
    .addClass('pulsante pulsante-rimuovi')
    .text('Rimuovi')
    .on('click', function () {
      rimuoviArticolo(articolo);
    })
    .appendTo(cellaAzioni);

  return riga;
}

function aggiornamentoCarrello(articolo, nuovaQuantita) {
  $.ajax({
    url: cartApiBaseUrl + '/items/' + encodeURIComponent(articolo.id),
    method: 'PUT',
    contentType: 'application/json',
    dataType: 'xml',
    headers: { 'X-Cart-Id': getCartId() },
    data: JSON.stringify({ quantity: nuovaQuantita })
  }).fail(function (xhr) {
    var messaggio = $(xhr.responseXML).find('messaggio').first().text();
    mostraNotificaCarrello((messaggio ? messaggio + ' ' : '') + 'Il carrello è stato ricaricato.', true);
    caricaCarrello();
  });
}

function rimuoviArticolo(articolo) {
  $.ajax({
    url: cartApiBaseUrl + '/items/' + encodeURIComponent(articolo.id),
    method: 'DELETE',
    headers: { 'X-Cart-Id': getCartId() }
  }).done(function () {
    articoliCarrello = $.grep(articoliCarrello, function (elemento) {
      return elemento.id !== articolo.id;
    });
    mostraCarrello();
  }).fail(function (xhr) {
    var messaggio = $(xhr.responseXML).find('messaggio').first().text();
    mostraNotificaCarrello(messaggio || 'Impossibile rimuovere il prodotto dal carrello.', true);
  });
}

function aggiornaTotale() {
  var totale = 0;

  $.each(articoliCarrello, function (indice, articolo) {
    totale = totale + articolo.prezzo * articolo.quantita;
  });

  $('#totale-carrello')
    .empty()
    .append($('<span>').addClass('totale-etichetta').text('Totale complessivo'))
    .append($('<strong>').addClass('totale-importo').text(formattaPrezzo(totale)));
}

```

**Spiegazione:** `caricaCarrello()`: GET del carrello con header X-Cart-Id, parsifica XML e popola la lista articoli. `mostraCarrello()`: renderizza la tabella con controlli quantità e rimozione. `aggiornamentoCarrello()`: PUT della nuova quantità. `rimuoviArticolo()`: DELETE del prodotto. `aggiornaTotale()`: calcola e mostra il totale.

#### `CartController.java`

```java
package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.dto.request.UpdateCartItemRequest;
import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.service.CartService;
import com.shop404.cartorders.service.CartXmlService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}", allowCredentials = "false")
public class CartController {
    private static final String CART_HEADER = "X-Cart-Id";
    private final CartService cartService;
    private final CartXmlService cartXmlService;

    public CartController(CartService cartService, CartXmlService cartXmlService) {
        this.cartService = cartService;
        this.cartXmlService = cartXmlService;
    }

    @GetMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> get(@RequestHeader(value = CART_HEADER, required = false) String cartId,
                                      HttpServletRequest request) {
        CartResponse cart = cartService.getActiveCart(readKey(cartId));
        return XmlResponses.ok(cartXmlService.toXml(cart));
    }

    @PostMapping(value = "/items", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> add(@RequestHeader(value = CART_HEADER, required = false) String cartId,
                                      @RequestBody AddCartItemRequest body) {
        CartResponse cart = cartService.addItem(readKey(cartId), body);
        return XmlResponses.ok(cartXmlService.toXml(cart));
    }

    @PutMapping(value = "/items/{productId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> update(@RequestHeader(value = CART_HEADER, required = false) String cartId,
                                         @PathVariable long productId, @RequestBody UpdateCartItemRequest body) {
        CartResponse cart = cartService.updateItem(readKey(cartId), productId, body);
        return XmlResponses.ok(cartXmlService.toXml(cart));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<Void> remove(@RequestHeader(value = CART_HEADER, required = false) String cartId,
                                       @PathVariable long productId) {
        cartService.removeItem(readKey(cartId), productId);
        return ResponseEntity.noContent().build();
    }

    private UUID readKey(String value) {
        if (value == null || value.isBlank()) return UUID.randomUUID();
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Header X-Cart-Id non valido");
        }
    }
}
```

**Spiegazione metodi:** `get()`: GET carrello, legge header X-Cart-Id e ritorna XML. `add()`: POST items, aggiunge prodotto. `update()`: PUT items/{id}, aggiorna quantità. `remove()`: DELETE items/{id}, rimuove e retorna 204. `readKey()`: parsifica header UUID (genera random se assente). `xml()`: helper risposta XML.

#### `CartService.java`

```java
package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.dto.request.UpdateCartItemRequest;
import java.util.UUID;

/** Cart use-case contract. */
public interface CartService {
    CartResponse getActiveCart(UUID anonymousKey);
    CartResponse addItem(UUID anonymousKey, AddCartItemRequest request);
    CartResponse updateItem(UUID anonymousKey, long productId, UpdateCartItemRequest request);
    UUID removeItem(UUID anonymousKey, long productId);
}

```

**Spiegazione:** Interfaccia del servizio carrello: contratti per getActiveCart, addItem, updateItem, removeItem, tutti con chiave UUID del carrello anonimo.

#### `CartServiceImpl.java`

```java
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

```

**Spiegazione metodi:** `activeCart()`: trova o crea carrello attivo (nuovo UUID se chiave già used). `getActiveCart()`: ritorna carrello mappato con refresh snapshot. `addItem()`: valida request, legge prodotto dal catalogo, controlla disponibilità e stock (totale richiesto ≤ stock), aggiunge/aggiorna item, salva. `updateItem()`: simile, aggiorna quantità con controllo stock. `removeItem()`: rimuove item (404 se assente). `map()`: mappa entity a DTO, refresh snapshot dal catalogo, calcola subtotali e totale. `parseProduct()`: parsifica XML catalogo in record Product (id, nome, prezzo, immagine, available, stockQuantity).

#### `CartRepository.java`

```java
package com.shop404.cartorders.repository;

import com.shop404.cartorders.entity.Cart;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CartRepository extends JpaRepository<Cart, Long> {

    @EntityGraph(attributePaths = "items")
    @Query("select c from Cart c where c.anonymousKey = :key and c.status = 'ACTIVE'")
    Optional<Cart> findActiveByKey(@Param("key") UUID key);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("select c from Cart c where c.anonymousKey = :key and c.status = 'ACTIVE'")
    Optional<Cart> findActiveByKeyForCheckout(@Param("key") UUID key);

    @Query("select count(c) from Cart c where c.anonymousKey = :key")
    long countByAnonymousKey(@Param("key") UUID key);
}
```

**Spiegazione:** Interfaccia Spring Data JPA: `findActiveByKey()` (carrello attivo per chiave, con fetch items), `findActiveByKeyForCheckout()` (con lock pessimistico per checkout), `countByAnonymousKey()` (conteggio carrelli per chiave).

#### `Cart.java`

```java
package com.shop404.cartorders.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "carts")
public class Cart {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Convert(converter = UuidStringConverter.class)
    @Column(name = "anonymous_key", nullable = false, unique = true, columnDefinition = "char(36)")
    private UUID anonymousKey;

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CartItem> items = new ArrayList<>();

    protected Cart() { }

    public Cart(UUID key, User user) {
        this.anonymousKey = key;
        this.user = user;
    }

    public void addItem(CartItem item) {
        items.add(item);
        item.setCart(this);
    }

    public void removeItem(CartItem item) {
        items.remove(item);
        item.setCart(null);
    }

    public Long getId() { return id; }
    public UUID getAnonymousKey() { return anonymousKey; }
    public String getStatus() { return status; }
    public List<CartItem> getItems() { return items; }
    public void setStatus(String status) { this.status = status; }
}
```

**Spiegazione:** Entity JPA della tabella `carts`: id, utente (ManyToOne), anonymousKey (UUID unico), status (ACTIVE/CHECKED_OUT), date create/update, lista items (OneToMany con cascade). Metodi `addItem()` e `removeItem()` gestiscono la bidirectional link.

#### `CartItem.java`

```java
package com.shop404.cartorders.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;

@Entity
@Table(name = "cart_items",
        uniqueConstraints = @UniqueConstraint(name = "uq_cart_product", columnNames = {"cart_id", "product_id"}))
public class CartItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    private Cart cart;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(length = 255)
    private String image;

    @Column(nullable = false)
    private int quantity;

    protected CartItem() { }

    public CartItem(long id, String name, BigDecimal price, String image, int qty) {
        this.productId = id;
        this.productName = name;
        this.unitPrice = price;
        this.image = image;
        this.quantity = qty;
    }

    void setCart(Cart cart) { this.cart = cart; }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public String getImage() { return image; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public void refreshSnapshot(String name, BigDecimal price, String image) {
        this.productName = name;
        this.unitPrice = price;
        this.image = image;
    }
}
```

**Spiegazione:** Entity JPA della tabella `cart_items`: snapshot del prodotto al momento dell'aggiunta (productId, nome, prezzo unitario, immagine, quantità) e riferimento al carrello. `refreshSnapshot()` aggiorna nome/prezzo/immagine dai dati catalago.

#### `User.java`

```java
package com.shop404.cartorders.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 254)
    private String email;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "display_name", length = 120)
    private String displayName;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    protected User() { }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getDisplayName() { return displayName; }
    public boolean isActive() { return active; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
```

**Spiegazione:** Entity JPA della tabella `users`: modello predisposto per multi-utente futura (id, email, passwordHash, displayName, active). Attualmente un solo utente logico (id=1).

#### `UserRepository.java`

```java
package com.shop404.cartorders.repository;
import com.shop404.cartorders.entity.User; import org.springframework.data.jpa.repository.JpaRepository;
public interface UserRepository extends JpaRepository<User,Long> {}

```

**Spiegazione:** Interfaccia Spring Data JPA standard per l'entity User.

---

## Funzionalità 3: Checkout

Flusso: frontend → CheckoutController → CheckoutServiceImpl → reservation stock sul catalogo (HTTP) → OrderRepository → Order/OrderItem → DB.

#### `checkout.js (frontend)`

```javascript
$(document).ready(function () {
  $('#checkout').on('click', function () {
    var pulsante = $(this).prop('disabled', true).text('Registrazione in corso...');
    var stato = $('#checkout-messaggio').removeClass('checkout-messaggio-errore')
      .text('Stiamo registrando il tuo ordine.')
      .prop('hidden', false);
    var apiBaseUrl = ($('meta[name="catalog-api-base-url"]').attr('content') || 'http://localhost:8080/api/catalog').replace(/\/catalog\/?$/, '');
    $.ajax({
      url: apiBaseUrl + '/checkout',
      method: 'POST',
      dataType: 'xml',
      headers: { 'X-Cart-Id': getCartId() }
    })
      .done(function (xml, textStatus, xhr) {
        var newCartId = xhr.getResponseHeader('X-Cart-Id');
        if (newCartId) setCartId(newCartId);
        var ordine = new XMLSerializer().serializeToString(xml);
        sessionStorage.setItem('shop404-last-order', ordine);
        var id = $(xml).find('ordine').first().attr('id');
        window.location.href = id ? 'conferma.html?id=' + encodeURIComponent(id) : 'conferma.html';
      })
      .fail(function (xhr) {
        var messaggio = $(xhr.responseXML).find('messaggio').first().text() || 'Impossibile completare l’ordine. Riprova.';
        pulsante.prop('disabled', false).text('Concludi ordine');
        stato.addClass('checkout-messaggio-errore').text(messaggio);
        window.alert(messaggio);
        if (xhr.status === 400) {
          pulsante.prop('disabled', true);
          caricaCarrello();
        }
      });
  });
});

```

**Spiegazione:** Al click su checkout fa POST /api/checkout con header X-Cart-Id; in caso di successo salva l'ordine in sessionStorage e redirige alla pagina conferma; in caso di errore mostra il messaggio del server.

#### `CheckoutController.java`

```java
package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.service.CheckoutService;
import com.shop404.cartorders.xml.OrderXmlWriter;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/checkout")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}", allowCredentials = "false")
public class CheckoutController {
    private static final String CART_HEADER = "X-Cart-Id";
    private final CheckoutService checkoutService;
    private final OrderXmlWriter writer;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
        this.writer = new OrderXmlWriter();
    }

    @PostMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> checkout(@RequestHeader(value = CART_HEADER, required = false) String cartId) {
        UUID oldKey = parse(cartId);
        UUID next = UUID.randomUUID();
        OrderResponse order = checkoutService.checkout(oldKey, next);
        return ResponseEntity.ok()
                .contentType(com.shop404.cartorders.xml.JaxbXmlCodec.APPLICATION_XML_UTF8)
                .header("X-Cart-Id", next.toString())
                .body(writer.toXml(order));
    }

    private UUID parse(String key) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("Header X-Cart-Id mancante");
        try {
            return UUID.fromString(key);
        } catch (Exception e) {
            throw new IllegalArgumentException("Header X-Cart-Id non valido");
        }
    }
}

```

**Spiegazione metodi:** `checkout()`: legge old cartId, genera next UUID, chiama service, ritorna ordine XML con header X-Cart-Id=new per rotates il carrello. `parse()`: parsifica UUID header.

#### `CheckoutService.java`

```java
package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.OrderResponse;
import java.util.UUID;

/** Checkout use-case contract. */
public interface CheckoutService {
    OrderResponse checkout(UUID anonymousKey, UUID nextAnonymousKey);
}

```

**Spiegazione:** Interfaccia: contratto `checkout(oldsKey, nextKey)` che restituisce l'ordine creato.

#### `CheckoutServiceImpl.java`

```java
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

```

**Spiegazione metodi:** `checkout()`: transazionale — valida chiavi, lock=carrello con lock pessimistico, verifica non vuoto, kontrolla disponibilità di ogni item dal catalogo (raccoglie non disponibili), se qualcuno non disponibile blocca checkout; crea reservations e chiama catalog.reserveStock() (atomico HTTP); nel try crea ordine con totale, salva, svuota carrello, marca CHECKED_OUT, crea nuovo carrello; nel catch compensa con catalog.releaseStock() e rilancia. `readProduct()`: parsifica XML prodotto. `map()`: mappa order a DTO.

#### `OrderRepository.java`

```java
package com.shop404.cartorders.repository;

import com.shop404.cartorders.entity.Order;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "items")
    List<Order> findAllByOrderByCreatedAtDesc();

    @Override
    @EntityGraph(attributePaths = "items")
    Optional<Order> findById(Long id);
}
```

**Spiegazione:** Interfaccia Spring Data JPA per `Order`: `findAllByOrderByCreatedAtDesc()` per storico ordinato, `findById()` standard.

#### `Order.java`

```java
package com.shop404.cartorders.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity(name = "ShopOrder")
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Convert(converter = UuidStringConverter.class)
    @Column(name = "anonymous_key", nullable = false, columnDefinition = "char(36)")
    private UUID anonymousKey;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false, length = 30)
    private String status = "CONFIRMED";

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() { }

    public Order(UUID key, BigDecimal total, User user) {
        this.anonymousKey = key;
        this.total = total;
        this.user = user;
        this.createdAt = LocalDateTime.now();
    }

    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
    }

    public Long getId() { return id; }
    public UUID getAnonymousKey() { return anonymousKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getStatus() { return status; }
    public BigDecimal getTotal() { return total; }
    public List<OrderItem> getItems() { return items; }
}
```

**Spiegazione:** Entity JPA tabella `orders`: id, anonymousKey, utente, totale, status, createdAt, lista order items (cascade).

#### `OrderItem.java`

```java
package com.shop404.cartorders.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "order_items")
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(length = 255)
    private String image;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "line_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;

    protected OrderItem() { }

    public OrderItem(long id, String name, BigDecimal price, String image, int qty) {
        this.productId = id;
        this.productName = name;
        this.unitPrice = price;
        this.image = image;
        this.quantity = qty;
        this.lineTotal = price.multiply(BigDecimal.valueOf(qty));
    }

    void setOrder(Order order) { this.order = order; }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public String getImage() { return image; }
    public int getQuantity() { return quantity; }
    public BigDecimal getLineTotal() { return lineTotal; }
}
```

**Spiegazione:** Entity JPA tabella `order_items`: snapshot del prodotto ordinato (productId, nome, prezzo unitario, immagine, quantità) con subtotale calcolato.

---

## Funzionalità 4: Storico Ordini


#### `ordini.js (frontend)`

```javascript
$(function () {
  var apiBaseUrl = ($('meta[name="catalog-api-base-url"]').attr('content') || 'http://localhost:8080/api/catalog').replace(/\/catalog\/?$/, '');
  var stato = $('#stato-ordini');
  var elenco = $('#elenco-ordini');

  // UUID fixo single-user:.functions across diversi origins
  function getCartId() {
    return '00000000-0000-4000-8000-000000000001';
  }

  function aggiornaContatoreCarrello() {
    $.ajax({
      url: apiBaseUrl + '/cart',
      dataType: 'xml',
      headers: { 'X-Cart-Id': getCartId() }
    }).done(function (xml) {
      var totale = 0;
      $(xml).find('carrello > elemento').each(function () {
        totale += parseInt($(this).find('quantita').text(), 10) || 0;
      });
      $('#contatore-carrello').text(totale);
    });
  }

  aggiornaContatoreCarrello();
  caricaOrdini();

  function caricaOrdini() {
    stato.removeClass('ordini-stato-errore').text('Caricamento dello storico ordini...').show();
    elenco.empty();

    $.ajax({
      url: apiBaseUrl + '/orders',
      method: 'GET',
      dataType: 'xml'
    }).done(function (xml) {
      var ordini = $(xml).find('ordini > ordine');
      stato.hide();

      if (!ordini.length) {
        mostraStoricoVuoto();
        return;
      }

      ordini.each(function () {
        elenco.append(creaSchedaOrdine($(this)));
      });
    }).fail(function (xhr) {
      var messaggio = messaggioErrore(xhr);
      stato.empty()
        .addClass('ordini-stato-errore')
        .append($('<span>').text(messaggio || 'Lo storico ordini non è al momento disponibile.'))
        .append($('<button>').attr('type', 'button').addClass('ordini-riprova').text('Riprova').on('click', caricaOrdini))
        .show();
    });
  }

  function mostraStoricoVuoto() {
    var vuoto = $('<section>').addClass('ordini-vuoto');
    $('<h3>').text('Non hai ancora effettuato ordini').appendTo(vuoto);
    $('<p>').text('Quando completerai un acquisto, troverai qui il riepilogo e i prodotti ordinati.').appendTo(vuoto);
    $('<a>').attr('href', 'index.html').addClass('pulsante ordini-vuoto-azione').text('Scopri il catalogo').appendTo(vuoto);
    elenco.append(vuoto);
  }

  function creaSchedaOrdine(ordine) {
    var id = ordine.attr('id') || '';
    var scheda = $('<article>').addClass('ordine-card');
    var intestazione = $('<header>').addClass('ordine-card-testata').appendTo(scheda);
    var riepilogo = $('<div>').addClass('ordine-riepilogo').appendTo(intestazione);
    var dettagli = $('<div>').addClass('ordine-dettagli').appendTo(intestazione);

    $('<p>').addClass('ordine-etichetta').text('Ordine #' + id).appendTo(riepilogo);
    $('<span>').addClass('ordine-stato').text(formattaStato(ordine.find('stato').first().text())).appendTo(riepilogo);
    $('<p>').addClass('ordine-data').text(formattaData(ordine.find('data').first().text())).appendTo(dettagli);
    $('<span>').addClass('ordine-totale-etichetta').text('Totale').appendTo(dettagli);
    $('<strong>').addClass('ordine-totale').text(formattaPrezzo(ordine.find('totale').first().text())).appendTo(dettagli);

    var contenuto = $('<div>').addClass('ordine-card-contenuto').appendTo(scheda);
    $('<h3>').addClass('ordine-prodotti-titolo').text('Prodotti acquistati').appendTo(contenuto);
    var elementi = ordine.find('elementi > elemento');
    var lista = $('<ul>').addClass('ordine-elementi').appendTo(contenuto);

    elementi.each(function () {
      lista.append(creaRigaProdotto($(this)));
    });

    if (!elementi.length) {
      $('<p>').addClass('ordine-senza-prodotti').text('I dettagli dei prodotti non sono disponibili.').appendTo(lista);
    }

    return scheda;
  }

  function creaRigaProdotto(elemento) {
    var idProdotto = Number(elemento.find('idProdotto').first().text());
    var quantita = Number(elemento.find('quantita').first().text());
    var riga = $('<li>').addClass('ordine-elemento');
    var descrizione = $('<div>').addClass('ordine-elemento-descrizione').appendTo(riga);
    var nome = elemento.find('nome').first().text().trim();

    $('<strong>').text(nome || 'Prodotto').appendTo(descrizione);
    $('<span>').text('Quantità: ' + (Number.isInteger(quantita) && quantita > 0 ? quantita : '—')).appendTo(descrizione);
    $('<span>').addClass('ordine-elemento-subtotale')
      .text(formattaPrezzo(elemento.find('subtotale').first().text()))
      .appendTo(riga);

    var valido = Number.isSafeInteger(idProdotto) && idProdotto > 0 && Number.isInteger(quantita) && quantita > 0;
    var pulsante = $('<button>').attr('type', 'button').addClass('ordine-aggiungi')
      .text('Aggiungi al carrello').prop('disabled', !valido).appendTo(riga);
    var feedback = $('<span>').addClass('ordine-elemento-feedback').attr('role', 'status').appendTo(riga);

    pulsante.on('click', function () {
      pulsante.prop('disabled', true).text('Aggiunta...');
      feedback.removeClass('ordine-feedback-errore').text('');

      $.ajax({
        url: apiBaseUrl + '/cart/items',
        method: 'POST',
        contentType: 'application/json',
        dataType: 'xml',
        headers: { 'X-Cart-Id': getCartId() },
        data: JSON.stringify({ productId: idProdotto, quantity: quantita })
      }).done(function () {
        feedback.text('Aggiunto al carrello.');
        aggiornaContatoreCarrello();
      }).fail(function (xhr) {
        feedback.addClass('ordine-feedback-errore')
          .text(messaggioErrore(xhr) || 'Non è stato possibile aggiungere il prodotto.');
      }).always(function () {
        pulsante.prop('disabled', false).text('Aggiungi al carrello');
      });
    });

    return riga;
  }

  function messaggioErrore(xhr) {
    return xhr.responseXML ? $(xhr.responseXML).find('messaggio').first().text().trim() : '';
  }
});

function formattaPrezzo(valore) {
  var prezzo = Number(valore);
  return Number.isFinite(prezzo)
    ? prezzo.toLocaleString('it-IT', { style: 'currency', currency: 'EUR' })
    : '—';
}

function formattaData(valore) {
  var parti = /^(\d{4})-(\d{2})-(\d{2})(?:T(\d{2}):(\d{2})(?::(\d{2}))?)?$/.exec((valore || '').trim());
  if (!parti) return valore || 'Data non disponibile';

  var data = new Date(Number(parti[1]), Number(parti[2]) - 1, Number(parti[3]),
    Number(parti[4] || 0), Number(parti[5] || 0), Number(parti[6] || 0));
  if (Number.isNaN(data.getTime())) return 'Data non disponibile';

  return data.toLocaleString('it-IT', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  });
}

function formattaStato(valore) {
  var stati = {
    COMPLETED: 'Completato',
    CONFIRMED: 'Confermato',
    CREATED: 'Confermato',
    PENDING: 'In elaborazione',
    CANCELLED: 'Annullato',
    CANCELED: 'Annullato'
  };
  var stato = (valore || '').trim();
  return stati[stato.toUpperCase()] || stato || 'Stato non disponibile';
}

```

**Spiegazione:** `caricaOrdini()`: GET /api/orders e renderizza le card ordine. `creaSchedaOrdine()`: costruisce la card con dettagli. `creaRigaProdotto()`: riga prodotto con pulsante 'Aggiungi al carrello' che fa POST /api/cart/items. `aggiornaContatoreCarrello()`: aggiorna il badge carrello.

#### `OrderController.java`

```java
package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.exception.NotFoundException;
import com.shop404.cartorders.service.OrderService;
import com.shop404.cartorders.xml.JaxbXmlCodec;
import com.shop404.cartorders.xml.OrderXmlWriter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}", allowCredentials = "false")
public class OrderController {
    private final OrderService orderService;
    private final OrderXmlWriter writer = new OrderXmlWriter();

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> all() {
        return ResponseEntity.ok().contentType(JaxbXmlCodec.APPLICATION_XML_UTF8)
                .body(writer.toHistoryXml(orderService.findAll()));
    }

    @GetMapping(value = "/{orderId}", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> byId(@PathVariable long orderId) {
        OrderResponse order = orderService.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Ordine non trovato"));
        return ResponseEntity.ok().contentType(JaxbXmlCodec.APPLICATION_XML_UTF8)
                .body(writer.toXml(order));
    }
}
```

**Spiegazione metodi:** `all()`: GET /api/orders, ritorna XML storico. `byId()`: GET /api/orders/{id}, 404 se inesistente.

#### `OrderService.java`

```java
package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.OrderResponse;
import java.util.List;
import java.util.Optional;

/** Order history use-case contract. */
public interface OrderService {
    List<OrderResponse> findAll();
    Optional<OrderResponse> findById(long orderId);
}

```

**Spiegazione:** Interfaccia: `findAll()` e `findById()` che restituiscono DTO OrderResponse.

#### `OrderServiceImpl.java`

```java
package com.shop404.cartorders.service.impl;

import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.service.OrderService;
import org.springframework.stereotype.Service;
import com.shop404.cartorders.repository.OrderRepository; import com.shop404.cartorders.entity.Order; import com.shop404.cartorders.dto.response.OrderItemResponse;
import java.util.List;
import java.util.Optional;

@Service
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orders; public OrderServiceImpl(OrderRepository orders){this.orders=orders;}
    @Override public List<OrderResponse> findAll(){return orders.findAllByOrderByCreatedAtDesc().stream().map(this::map).toList();}
    @Override public Optional<OrderResponse> findById(long id){return orders.findById(id).map(this::map);}
    private OrderResponse map(Order o){var items=o.getItems().stream().map(i->new OrderItemResponse(i.getProductId(),i.getProductName(),i.getUnitPrice(),i.getImage(),i.getQuantity(),i.getLineTotal())).toList();return new OrderResponse(o.getId(),o.getAnonymousKey(),o.getCreatedAt(),o.getStatus(),o.getTotal(),items);}
}

```

**Spiegazione metodi:** `findAll()`: ordini ordinati per createdAt desc, mappati a DTO. `findById()`: singolo ordine mappato. `map()`: converte entity Order in OrderResponse con items.

---

## Funzionalità 5: Proxy Immagini Catalogo


#### `CatalogImageProxyController.java`

```java
package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.response.CatalogImage;
import com.shop404.cartorders.service.ProductCatalogClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}")
public class CatalogImageProxyController {
    private final ProductCatalogClient productCatalogClient;

    public CatalogImageProxyController(ProductCatalogClient productCatalogClient) {
        this.productCatalogClient = productCatalogClient;
    }

    @GetMapping("/api/catalog/images/{imageName}")
    public ResponseEntity<byte[]> apiImage(@PathVariable String imageName) {
        return serve(imageName);
    }

    @GetMapping("/images/{imageName}")
    public ResponseEntity<byte[]> catalogImage(@PathVariable String imageName) {
        return serve(imageName);
    }

    private ResponseEntity<byte[]> serve(String imageName) {
        CatalogImage image = productCatalogClient.getImage(imageName);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .body(image.content());
    }
}

```

**Spiegazione:** Forwarda le richieste delle immagini prodotto al servizio catalogo Jakarta via `ProductCatalogClient.getImage()`, restituendo i byte con il content type korretto.

---

## Gestione Errori


#### `ApiExceptionHandler.java`

```java
package com.shop404.cartorders.exception;

import com.shop404.cartorders.xml.ApiErrorXml;
import com.shop404.cartorders.xml.JaxbXmlCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<String> notFound(NotFoundException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(CatalogUnavailableException.class)
    ResponseEntity<String> unavailable(CatalogUnavailableException e) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<String> badRequest(IllegalArgumentException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage() == null ? "Richiesta non valida" : e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<String> unreadableBody(HttpMessageNotReadableException e) {
        return error(HttpStatus.BAD_REQUEST, "Richiesta non valida");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<String> missingParameter(MissingServletRequestParameterException e) {
        return error(HttpStatus.BAD_REQUEST, "Parametro obbligatorio mancante: " + e.getParameterName());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<String> badType(MethodArgumentTypeMismatchException e) {
        return error(HttpStatus.BAD_REQUEST, "Parametro non valido: " + e.getName());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<String> methodNotAllowed(HttpRequestMethodNotSupportedException e) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, "Metodo HTTP non supportato");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<String> unsupportedMediaType(HttpMediaTypeNotSupportedException e) {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo di contenuto non supportato");
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    ResponseEntity<String> notAcceptable(HttpMediaTypeNotAcceptableException e) {
        return error(HttpStatus.NOT_ACCEPTABLE, "Tipo di risposta non supportato");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<String> resourceNotFound(NoResourceFoundException e) {
        return error(HttpStatus.NOT_FOUND, "Risorsa non trovata");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<String> serverError(Exception e) {
        log.error("Errore API", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Errore interno del servizio");
    }

    private ResponseEntity<String> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(JaxbXmlCodec.APPLICATION_XML_UTF8)
                .body(JaxbXmlCodec.marshal(new ApiErrorXml(message)));
    }
}

```

**Spiegazione:** @RestControllerAdvice che mappa le eccezioni a risposte XML di errore: NotFoundException→404, CatalogUnavailableException→503, IllegalArgumentException→400, HttpMessageNotReadable→400, MissingServletRequestParameter→400, MethodArgumentTypeMismatch→400, HttpRequestMethodNotSupported→405, HttpMediaTypeNotSupported→415, HttpMediaTypeNotAcceptable→406, NoResourceFound→404, Exception generica→500 (loggata).

#### `NotFoundException.java`

```java
package com.shop404.cartorders.exception;

public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
```

**Spiegazione:** Eccezione per risorse non trovate (404).

#### `CatalogUnavailableException.java`

```java
package com.shop404.cartorders.exception;

public class CatalogUnavailableException extends RuntimeException {
    public CatalogUnavailableException(String message) {
        super(message);
    }

    public CatalogUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
```

**Spiegazione:** Eccezione per servizio catalogo non disponibile (503).

---

## Application Main


#### `Shop404CartOrdersApplication.java`

```java
package com.shop404.cartorders;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class Shop404CartOrdersApplication {

    public static void main(String[] args) {
        SpringApplication.run(Shop404CartOrdersApplication.class, args);
    }

}

```

**Spiegazione:** Classe main di Spring Boot con @SpringBootApplication che avvia l'application.

---

## Appendice: DTO e XML (codice completo)


#### `dto/request/AddCartItemRequest.java`

```java
package com.shop404.cartorders.dto.request;

public record AddCartItemRequest(Long productId, Integer quantity) { }
```

**Spiegazione:** DTO di request JSON per le operazioni sul carrello (productId, quantity).

#### `dto/request/UpdateCartItemRequest.java`

```java
package com.shop404.cartorders.dto.request;

public record UpdateCartItemRequest(Integer quantity) { }
```

**Spiegazione:** DTO di request JSON per le operazioni sul carrello (productId, quantity).

#### `dto/request/StockReservation.java`

```java
package com.shop404.cartorders.dto.request;

public record StockReservation(long productId, int quantity) { }

```

**Spiegazione:** DTO di request JSON per le operazioni sul carrello (productId, quantity).

#### `dto/response/CartResponse.java`

```java
package com.shop404.cartorders.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CartResponse(UUID anonymousKey, List<CartItemResponse> items, BigDecimal total) { }
```

**Spiegazione:** DTO di response per serializzazione XML/JSON delle risposte API.

#### `dto/response/CartItemResponse.java`

```java
package com.shop404.cartorders.dto.response;

import java.math.BigDecimal;

public record CartItemResponse(long productId, String productName, BigDecimal unitPrice, String image,
                               int quantity, BigDecimal lineTotal, boolean available) { }
```

**Spiegazione:** DTO di response per serializzazione XML/JSON delle risposte API.

#### `dto/response/OrderResponse.java`

```java
package com.shop404.cartorders.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record OrderResponse(long id, UUID anonymousKey, LocalDateTime createdAt, String status,
                            BigDecimal total, List<OrderItemResponse> items) { }
```

**Spiegazione:** DTO di response per serializzazione XML/JSON delle risposte API.

#### `dto/response/OrderItemResponse.java`

```java
package com.shop404.cartorders.dto.response;

import java.math.BigDecimal;

public record OrderItemResponse(long productId, String productName, BigDecimal unitPrice, String image,
                                int quantity, BigDecimal lineTotal) { }
```

**Spiegazione:** DTO di response per serializzazione XML/JSON delle risposte API.

#### `dto/response/CatalogImage.java`

```java
package com.shop404.cartorders.dto.response;

/** Immagine del catalogo inoltrata dal servizio Jakarta. */
public record CatalogImage(byte[] content, String contentType) { }

```

**Spiegazione:** DTO di response per serializzazione XML/JSON delle risposte API.

#### `xml/CartXml.java`

```java
package com.shop404.cartorders.xml;

import com.shop404.cartorders.dto.response.CartItemResponse;
import com.shop404.cartorders.dto.response.CartResponse;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "carrello")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = "items")
public class CartXml {
    @XmlElement(name = "elemento")
    private List<Item> items = new ArrayList<>();

    public CartXml() { }

    public CartXml(CartResponse response) {
        items = response.items().stream().map(Item::new).toList();
    }

    public List<Item> getItems() { return items; }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"productId", "name", "unitPrice", "quantity", "image", "available"})
    public static class Item {
        @XmlElement(name = "idProdotto")
        private long productId;
        @XmlElement(name = "nome")
        private String name;
        @XmlElement(name = "prezzoUnitario")
        private String unitPrice;
        @XmlElement(name = "quantita")
        private int quantity;
        @XmlElement(name = "immagine")
        private String image;
        @XmlElement(name = "disponibile")
        private boolean available;

        public Item() { }

        private Item(CartItemResponse item) {
            productId = item.productId();
            name = item.productName();
            unitPrice = item.unitPrice().toPlainString();
            quantity = item.quantity();
            image = item.image() == null ? "" : item.image();
            available = item.available();
        }

        public String getName() { return name; }
        public String getUnitPrice() { return unitPrice; }
        public int getQuantity() { return quantity; }
        public String getImage() { return image; }
        public boolean isAvailable() { return available; }
    }
}

```

**Spiegazione:** Classe XML JAXB o helper codec per serializzazione/deserializzazione delle risposte XML tra frontend, backend Spring e catalogo Jakarta.

#### `xml/OrderXml.java`

```java
package com.shop404.cartorders.xml;

import com.shop404.cartorders.dto.response.OrderItemResponse;
import com.shop404.cartorders.dto.response.OrderResponse;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElementWrapper;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "ordine")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = {"date", "status", "total", "items"})
public class OrderXml {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @XmlAttribute(name = "id")
    private long id;
    @XmlElement(name = "data")
    private String date;
    @XmlElement(name = "stato")
    private String status;
    @XmlElement(name = "totale")
    private String total;
    @XmlElementWrapper(name = "elementi")
    @XmlElement(name = "elemento")
    private List<Item> items = new ArrayList<>();

    public OrderXml() { }

    public OrderXml(OrderResponse order) {
        id = order.id();
        date = order.createdAt() == null ? "" : DATE_FORMAT.format(order.createdAt());
        status = text(order.status());
        total = order.total().toPlainString();
        items = order.items().stream().map(Item::new).toList();
    }

    public long getId() { return id; }
    public String getDate() { return date; }
    public String getStatus() { return status; }
    public String getTotal() { return total; }
    public List<Item> getItems() { return items; }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"productId", "name", "unitPrice", "quantity", "image", "subtotal"})
    public static class Item {
        @XmlElement(name = "idProdotto")
        private long productId;
        @XmlElement(name = "nome")
        private String name;
        @XmlElement(name = "prezzoUnitario")
        private String unitPrice;
        @XmlElement(name = "quantita")
        private int quantity;
        @XmlElement(name = "immagine")
        private String image;
        @XmlElement(name = "subtotale")
        private String subtotal;

        public Item() { }

        private Item(OrderItemResponse item) {
            productId = item.productId();
            name = text(item.productName());
            unitPrice = item.unitPrice().toPlainString();
            quantity = item.quantity();
            image = item.image() == null ? "" : item.image();
            subtotal = item.lineTotal().toPlainString();
        }

        public String getName() { return name; }
        public int getQuantity() { return quantity; }
        public String getSubtotal() { return subtotal; }
    }

    private static String text(String value) { return value == null ? "" : value; }
}

```

**Spiegazione:** Classe XML JAXB o helper codec per serializzazione/deserializzazione delle risposte XML tra frontend, backend Spring e catalogo Jakarta.

#### `xml/OrderHistoryXml.java`

```java
package com.shop404.cartorders.xml;

import com.shop404.cartorders.dto.response.OrderResponse;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.List;

@XmlRootElement(name = "ordini")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = "orders")
public class OrderHistoryXml {
    @XmlElement(name = "ordine")
    private List<OrderXml> orders;

    public OrderHistoryXml() { }

    public OrderHistoryXml(List<OrderResponse> orders) {
        this.orders = orders.stream().map(OrderXml::new).toList();
    }

    public List<OrderXml> getOrders() { return orders; }
}

```

**Spiegazione:** Classe XML JAXB o helper codec per serializzazione/deserializzazione delle risposte XML tra frontend, backend Spring e catalogo Jakarta.

#### `xml/OrderXmlWriter.java`

```java
package com.shop404.cartorders.xml;

import com.shop404.cartorders.dto.response.OrderResponse;
import java.util.List;

public class OrderXmlWriter {
    public String toXml(OrderResponse order) {
        return JaxbXmlCodec.marshal(new OrderXml(order));
    }

    public String toHistoryXml(List<OrderResponse> orders) {
        return JaxbXmlCodec.marshal(new OrderHistoryXml(orders));
    }
}

```

**Spiegazione:** Classe XML JAXB o helper codec per serializzazione/deserializzazione delle risposte XML tra frontend, backend Spring e catalogo Jakarta.

#### `xml/CatalogProductXml.java`

```java
package com.shop404.cartorders.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

@XmlRootElement(name = "prodotto")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = {"id", "name", "description", "extendedDescription", "price", "brand", "image", "availability", "stockQuantity"})
public class CatalogProductXml {
    private String id;
    @XmlElement(name = "nome")
    private String name;
    @XmlElement(name = "descrizione")
    private String description;
    @XmlElement(name = "descrizioneEstesa")
    private String extendedDescription;
    @XmlElement(name = "prezzo")
    private String price;
    @XmlElement(name = "marca")
    private String brand;
    @XmlElement(name = "immagine")
    private String image;
    @XmlElement(name = "disponibilita")
    private String availability;
    @XmlElement(name = "stockQuantity")
    private int stockQuantity;

    public CatalogProductXml() { }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getPrice() { return price; }
    public String getImage() { return image; }
    public String getAvailability() { return availability; }
    public int getStockQuantity() { return stockQuantity; }
}

```

**Spiegazione:** Classe XML JAXB o helper codec per serializzazione/deserializzazione delle risposte XML tra frontend, backend Spring e catalogo Jakarta.

#### `xml/CatalogProductXmlReader.java`

```java
package com.shop404.cartorders.xml;

import jakarta.xml.bind.JAXBException;
import java.util.List;

public final class CatalogProductXmlReader {
    private CatalogProductXmlReader() { }

    public static CatalogProductXml findProduct(String xml, long expectedId) throws JAXBException {
        for (CatalogProductXml product : readProducts(xml)) {
            if (Long.parseLong(product.getId()) == expectedId) return product;
        }
        return null;
    }

    private static List<CatalogProductXml> readProducts(String xml) throws JAXBException {
        try {
            return List.of(JaxbXmlCodec.unmarshal(xml, CatalogProductXml.class));
        } catch (JAXBException singleProductError) {
            try {
                return JaxbXmlCodec.unmarshal(xml, CatalogProductsXml.class).getProducts();
            } catch (JAXBException productsError) {
                productsError.addSuppressed(singleProductError);
                throw productsError;
            }
        }
    }
}

```

**Spiegazione:** Classe XML JAXB o helper codec per serializzazione/deserializzazione delle risposte XML tra frontend, backend Spring e catalogo Jakarta.

#### `xml/CatalogProductsXml.java`

```java
package com.shop404.cartorders.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "prodotti")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = "products")
public class CatalogProductsXml {
    @XmlAttribute(name = "categoria")
    private String category;
    @XmlElement(name = "prodotto")
    private List<CatalogProductXml> products = new ArrayList<>();

    public CatalogProductsXml() { }

    public List<CatalogProductXml> getProducts() { return products; }
}

```

**Spiegazione:** Classe XML JAXB o helper codec per serializzazione/deserializzazione delle risposte XML tra frontend, backend Spring e catalogo Jakarta.

#### `xml/InventoryReservationXml.java`

```java
package com.shop404.cartorders.xml;

import com.shop404.cartorders.dto.request.StockReservation;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.List;

@XmlRootElement(name = "prenotazione")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = "items")
public class InventoryReservationXml {
    @XmlElement(name = "elemento")
    private List<Item> items;

    public InventoryReservationXml() { }

    public InventoryReservationXml(List<StockReservation> reservations) {
        items = reservations.stream().map(Item::new).toList();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"productId", "quantity"})
    public static class Item {
        @XmlElement(name = "idProdotto")
        private long productId;
        @XmlElement(name = "quantita")
        private int quantity;

        public Item() { }

        private Item(StockReservation reservation) {
            productId = reservation.productId();
            quantity = reservation.quantity();
        }
    }
}

```

**Spiegazione:** Classe XML JAXB o helper codec per serializzazione/deserializzazione delle risposte XML tra frontend, backend Spring e catalogo Jakarta.

#### `xml/JaxbXmlCodec.java`

```java
package com.shop404.cartorders.xml;

import org.springframework.http.MediaType;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class JaxbXmlCodec {
    public static final MediaType APPLICATION_XML_UTF8 = MediaType.parseMediaType("application/xml;charset=UTF-8");
    private static final ConcurrentMap<Class<?>, JAXBContext> CONTEXTS = new ConcurrentHashMap<>();

    private JaxbXmlCodec() { }

    public static String marshal(Object value) {
        try {
            Marshaller marshaller = contextFor(value.getClass()).createMarshaller();
            marshaller.setProperty(Marshaller.JAXB_ENCODING, "UTF-8");
            marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, true);
            StringWriter writer = new StringWriter();
            marshaller.marshal(value, writer);
            return writer.toString();
        } catch (JAXBException e) {
            throw new IllegalStateException("Impossibile generare la risposta XML", e);
        }
    }

    public static <T> T unmarshal(String xml, Class<T> type) throws JAXBException {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty("javax.xml.stream.isSupportingExternalEntities", false);
        try {
            XMLStreamReader reader = factory.createXMLStreamReader(new StringReader(xml));
            try {
                return contextFor(type).createUnmarshaller().unmarshal(reader, type).getValue();
            } finally {
                reader.close();
            }
        } catch (XMLStreamException e) {
            throw new JAXBException("Impossibile leggere la risposta XML", e);
        }
    }

    private static JAXBContext contextFor(Class<?> type) {
        return CONTEXTS.computeIfAbsent(type, key -> {
            try {
                return JAXBContext.newInstance(key);
            } catch (JAXBException e) {
                throw new IllegalStateException("Impossibile inizializzare JAXB per " + key.getName(), e);
            }
        });
    }
}

```

**Spiegazione:** Classe XML JAXB o helper codec per serializzazione/deserializzazione delle risposte XML tra frontend, backend Spring e catalogo Jakarta.

#### `xml/ApiErrorXml.java`

```java
package com.shop404.cartorders.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

@XmlRootElement(name = "errore")
@XmlAccessorType(XmlAccessType.FIELD)
public class ApiErrorXml {
    @XmlElement(name = "messaggio")
    private String message;

    public ApiErrorXml() { }

    public ApiErrorXml(String message) {
        this.message = message == null ? "Errore" : message;
    }
}

```

**Spiegazione:** Classe XML JAXB o helper codec per serializzazione/deserializzazione delle risposte XML tra frontend, backend Spring e catalogo Jakarta.

#### `UuidStringConverter.java`

```java
package com.shop404.cartorders.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.UUID;

/** Stores UUID values as the schema's CHAR(36) representation. */
@Converter
public class UuidStringConverter implements AttributeConverter<UUID, String> {
    @Override
    public String convertToDatabaseColumn(UUID value) {
        return value == null ? null : value.toString();
    }

    @Override
    public UUID convertToEntityAttribute(String value) {
        return value == null ? null : UUID.fromString(value);
    }
}

```

**Spiegazione:** Converter JPA che converte UUID in stringa char(36) per la colonna `anonymous_key`.

---

*Documento integrals: codice completo + spiegazione per file. Backend Spring Boot shop404-cart-orders. Generato il 2026-12-24.*

#### `prodotti.js (frontend catalogo)`

```javascript
var prodottiCorrenti = [];
var versioneRichiestaCatalogo = 0;
var catalogApiBaseUrl = $('meta[name="catalog-api-base-url"]').attr('content') || 'http://localhost:8080/api/catalog';
var apiBaseUrl = catalogApiBaseUrl.replace(/\/catalog\/?$/, '');
var catalogImageBaseUrl = $('meta[name="catalog-image-base-url"]').attr('content')
  || window.location.origin + '/images';
var cartApiBaseUrl = apiBaseUrl + '/cart';
var timerNotificaCarrello;

// UUID fixo per single-user system:.functions across diversi origins (localhost/127.0.0.1)
var DEFAULT_CART_ID = '00000000-0000-4000-8000-000000000001';

function getCartId() {
  return DEFAULT_CART_ID;
}

function setCartId(id) {
  // No-op: con UUID fixo non serve aggiornare localStorage
}
function immagineUrl(value) {
  if (!value) return value;
  var imageName = value.match(/^\/?(?:api\/catalog\/)?images\/([^/?#]+)$/)
    || value.match(/^\/shop404-product-catalog\/images\/([^/?#]+)$/)
    || value.match(/^\/?immagini\/([^/?#]+)$/);
  if (!imageName) return value;
  return catalogImageBaseUrl.replace(/\/$/, '') + '/' + encodeURIComponent(imageName[1]);
}

$(document).ready(function () {
  if ($('#sidebar-categorie').length === 0) {
    return;
  }

  aggiornaContatoreCarrello();
  caricaTutteLeCategorie();

  $('#sidebar-categorie nav').on('click', '.categoria-link', function () {
    var categoria = $(this).val();
    var nomeCategoria = $(this).text().trim();
    $('.categoria-link').removeClass('attiva').attr('aria-current', null);
    $(this).addClass('attiva').attr('aria-current', 'true');
    $('#categoria-selezionata').text(nomeCategoria);
    $('#apri-categorie').attr('aria-label', 'Categoria selezionata: ' + nomeCategoria + '. Apri categorie');
    if (categoria === '') {
      caricaTutteLeCategorie();
    } else {
      caricaProdotti(categoria);
    }
    chiudiSidebarCategorie();
  });

  $('#apri-categorie').on('click', apriSidebarCategorie);
  $('#chiudi-categorie').on('click', chiudiSidebarCategorie);
  $('#sfondo-categorie').on('click', chiudiSidebarCategorie);

  $('#ricerca').on('input', function () {
    mostraProdotti(prodottiCorrenti);
  });

  $('#ordinamento').on('change', function () {
    mostraProdotti(prodottiCorrenti);
  });

  $('#azzera-filtri').on('click', function () {
    $('#ordinamento').val('predefinito');
    mostraProdotti(prodottiCorrenti);
  });

  $('#chiudi-modale').on('click', chiudiModale);
  $('.modale-sfondo').on('click', chiudiModale);

  $(document).on('keydown', function (evento) {
    if (evento.key === 'Tab' && $('#sidebar-categorie').hasClass('aperta')) {
      var elementiFocus = $('#sidebar-categorie').find('button, a[href], [tabindex]:not([tabindex="-1"])');
      var primo = elementiFocus.get(0);
      var ultimo = elementiFocus.get(elementiFocus.length - 1);

      if (evento.shiftKey && document.activeElement === primo) {
        evento.preventDefault();
        $(ultimo).focus();
      } else if (!evento.shiftKey && document.activeElement === ultimo) {
        evento.preventDefault();
        $(primo).focus();
      }
    }

    if (evento.key === 'Escape') {
      chiudiModale();
      chiudiSidebarCategorie();
    }
  });
});

function apriSidebarCategorie() {
  $('#sidebar-categorie').addClass('aperta').attr('aria-hidden', 'false').prop('inert', false);
  $('#sfondo-categorie').addClass('visibile').attr('aria-hidden', 'false');
  $('#apri-categorie').attr('aria-expanded', 'true');
  $('body').addClass('categorie-aperta');
  $('#chiudi-categorie').focus();
}

function chiudiSidebarCategorie() {
  var eraAperta = $('#sidebar-categorie').hasClass('aperta');
  $('#sidebar-categorie').removeClass('aperta').attr('aria-hidden', 'true').prop('inert', true);
  $('#sfondo-categorie').removeClass('visibile').attr('aria-hidden', 'true');
  $('#apri-categorie').attr('aria-expanded', 'false');
  $('body').removeClass('categorie-aperta');
  if (eraAperta) {
    $('#apri-categorie').focus();
  }
}

function caricaProdotti(categoria) {
  var versioneRichiesta = ++versioneRichiestaCatalogo;
  var url = catalogApiBaseUrl + '/products/random?category=' + encodeURIComponent(categoria);

  $('#elenco-prodotti').empty();
  $('#stato').text('Caricamento prodotti...').show();

  $.get(url, function (xml) {
    if (versioneRichiesta !== versioneRichiestaCatalogo) {
      return;
    }

    prodottiCorrenti = estraiProdotti(xml);
    mostraProdotti(prodottiCorrenti);
  }, 'xml').fail(function () {
    if (versioneRichiesta === versioneRichiestaCatalogo) {
      mostraErroreCatalogo();
    }
  });
}

function caricaTutteLeCategorie() {
  var versioneRichiesta = ++versioneRichiestaCatalogo;

  $('#elenco-prodotti').empty();
  $('#stato').text('Caricamento catalogo...').show();

  $.get(catalogApiBaseUrl + '/categories', function (xml) {
    if (versioneRichiesta !== versioneRichiestaCatalogo) {
      return;
    }

    var categorie = [];
    $(xml).find('categorie > categoria').each(function () {
      var nome = $(this).find('nome').first().text().trim();
      if (nome) {
        categorie.push(nome);
      }
    });

    mostraCategorie(categorie);
    if (categorie.length === 0) {
      prodottiCorrenti = [];
      mostraProdotti(prodottiCorrenti);
      return;
    }

    var prodottiPerCategoria = new Array(categorie.length);
    var richiestePendenti = categorie.length;
    var erroreRichiesta = false;

    function completaRichiesta() {
      richiestePendenti -= 1;
      if (richiestePendenti !== 0 || versioneRichiesta !== versioneRichiestaCatalogo) {
        return;
      }
      if (erroreRichiesta) {
        mostraErroreCatalogo();
        return;
      }
      prodottiCorrenti = [].concat.apply([], prodottiPerCategoria);
      mostraProdotti(prodottiCorrenti);
    }

    $.each(categorie, function (indice, categoria) {
      $.get(catalogApiBaseUrl + '/products/random?category=' + encodeURIComponent(categoria), function (productsXml) {
        if (versioneRichiesta === versioneRichiestaCatalogo) {
          prodottiPerCategoria[indice] = estraiProdotti(productsXml);
        }
        completaRichiesta();
      }, 'xml').fail(function () {
        erroreRichiesta = true;
        completaRichiesta();
      });
    });
  }, 'xml').fail(function () {
    if (versioneRichiesta === versioneRichiestaCatalogo) {
      mostraErroreCatalogo();
    }
  });
}

function mostraCategorie(categorie) {
  var navigazione = $('#sidebar-categorie nav[aria-label="Categorie prodotti"]');
  navigazione.find('.categoria-link[data-dinamica="true"]').remove();

  $.each(categorie, function (indice, categoria) {
    var etichetta = categoria.charAt(0).toLocaleUpperCase('it-IT') + categoria.slice(1);
    $('<button>')
      .attr('type', 'button')
      .addClass('categoria-link')
      .attr('data-dinamica', 'true')
      .val(categoria)
      .text(etichetta)
      .appendTo(navigazione);
  });
}

function mostraErroreCatalogo() {
  prodottiCorrenti = [];
  $('#elenco-prodotti').empty();
  $('#stato').text('Catalogo temporaneamente non disponibile. Riprova tra poco.').show();
}

function estraiProdotti(xml) {
  var prodotti = [];

  $(xml).find('prodotto').each(function () {
    var elemento = $(this);

    prodotti.push({
      id: elemento.find('id').text(),
      nome: elemento.find('nome').text(),
      marca: elemento.find('marca').text(),
      prezzo: parseFloat(elemento.find('prezzo').text()),
      immagine: elemento.find('immagine').text(),
      descrizione: elemento.find('descrizione').text(),
      descrizioneEstesa: elemento.find('descrizioneEstesa').text(),
      disponibilita: elemento.find('disponibilita').text()
    });
  });

  return prodotti;
}

function mostraProdotti(prodotti) {
  var risultati = filtraProdotti(prodotti);
  var contenitore = $('#elenco-prodotti');
  var stato = $('#stato').show();

  risultati = ordinaProdotti(risultati);
  contenitore.empty();

  if (prodotti.length === 0) {
    stato.text('Nessun prodotto disponibile');
    return;
  }

  if (risultati.length === 0) {
    stato.text('Nessun prodotto trovato con i criteri scelti.');
    return;
  }

  $.each(risultati, function (indice, prodotto) {
    contenitore.append(creaCard(prodotto));
  });

  stato.empty().hide();
}

function filtraProdotti(prodotti) {
  var parole = $('#ricerca').val().toLowerCase().trim().split(/\s+/);

  if (parole[0] === '') {
    return prodotti;
  }

  return $.grep(prodotti, function (prodotto) {
    var contenuto = (prodotto.nome + ' ' + prodotto.marca + ' ' + prodotto.descrizione + ' ' + prodotto.descrizioneEstesa).toLowerCase();
    var corrisponde = true;

    $.each(parole, function (indice, parola) {
      if (contenuto.indexOf(parola) === -1) {
        corrisponde = false;
        return false;
      }
    });

    return corrisponde;
  });
}

function ordinaProdotti(prodotti) {
  var criterio = $('#ordinamento').val();
  var copia = prodotti.slice();

  if (criterio === 'nome-asc') {
    copia.sort(function (a, b) {
      return a.nome.localeCompare(b.nome);
    });
  } else if (criterio === 'nome-desc') {
    copia.sort(function (a, b) {
      return b.nome.localeCompare(a.nome);
    });
  } else if (criterio === 'prezzo-asc') {
    copia.sort(function (a, b) {
      return a.prezzo - b.prezzo;
    });
  } else if (criterio === 'prezzo-desc') {
    copia.sort(function (a, b) {
      return b.prezzo - a.prezzo;
    });
  }

  return copia;
}

function creaCard(prodotto) {
  var card = $('<article>').addClass('card');
  var azioni = $('<div>').addClass('card-azioni');

  if (prodotto.immagine) {
    $('<img>')
      .attr('src', immagineUrl(prodotto.immagine))
      .attr('alt', prodotto.nome)
      .addClass('card-immagine')
      .on('click', function () {
        apriModale(prodotto);
      })
      .appendTo(card);
  }

  var corpo = $('<div>').addClass('card-corpo').appendTo(card);

  $('<p>').addClass('card-marca').text(prodotto.marca).appendTo(corpo);
  $('<h2>').addClass('card-nome').append(
    $('<button>')
      .attr('type', 'button')
      .text(prodotto.nome)
    .on('click', function () {
      apriModale(prodotto);
    })
  ).appendTo(corpo);
  $('<p>').addClass('card-descrizione').text(prodotto.descrizione).appendTo(corpo);
  $('<p>').addClass('card-prezzo').text(formattaPrezzo(prodotto.prezzo)).appendTo(corpo);
  $('<p>').addClass('card-disponibilita').text(prodotto.disponibilita).appendTo(corpo);

  $('<button>')
    .attr('type', 'button')
    .addClass('pulsante pulsante-secondario')
    .text('Visualizza dettagli')
    .on('click', function () {
      apriModale(prodotto);
    })
    .appendTo(azioni);

  $('<button>')
    .attr('type', 'button')
    .addClass('pulsante')
    .addClass('pulsante-aggiungi-carrello')
    .text('Aggiungi al carrello')
    .on('click', function () {
      aggiungiAlCarrello(prodotto, $(this));
    })
    .appendTo(azioni);

  azioni.appendTo(corpo);

  return card;
}

function formattaPrezzo(prezzo) {
  return prezzo.toFixed(2).replace('.', ',') + ' €';
}

function apriModale(prodotto) {
  var contenuto = $('#contenuto-modale');

  contenuto.empty();

  if (prodotto.immagine) {
    $('<img>')
      .attr('src', immagineUrl(prodotto.immagine))
      .attr('alt', prodotto.nome)
      .addClass('modale-immagine')
      .appendTo(contenuto);
  }

  $('<h2>').attr('id', 'modale-titolo').text(prodotto.nome).appendTo(contenuto);
  $('<p>').addClass('modale-marca').text(prodotto.marca).appendTo(contenuto);
  $('<p>').addClass('modale-prezzo').text(formattaPrezzo(prodotto.prezzo)).appendTo(contenuto);
  $('<p>').addClass('modale-descrizione').text(prodotto.descrizioneEstesa || prodotto.descrizione).appendTo(contenuto);
  $('<p>').addClass('modale-disponibilita').text('Disponibilità: ' + prodotto.disponibilita).appendTo(contenuto);

  $('<button>')
    .attr('type', 'button')
    .addClass('pulsante')
    .addClass('pulsante-aggiungi-carrello')
    .text('Aggiungi al carrello')
    .on('click', function () {
      aggiungiAlCarrello(prodotto, $(this));
      chiudiModale();
    })
    .appendTo(contenuto);

  $('#modale-prodotto').addClass('aperta');
  $('body').addClass('modale-aperta');
}

function chiudiModale() {
  $('#modale-prodotto').removeClass('aperta');
  $('body').removeClass('modale-aperta');
  $('#contenuto-modale').empty();
}

function aggiungiAlCarrello(prodotto, pulsante) {
  if (prodotto.disponibilita !== 'Disponibile') {
    window.alert('Prodotto non disponibile: non è stato aggiunto al carrello.');
    return;
  }
  if (pulsante) pulsante.prop('disabled', true);
  $.ajax({
    url: cartApiBaseUrl + '/items',
    method: 'POST',
    contentType: 'application/json',
    dataType: 'xml',
    headers: { 'X-Cart-Id': getCartId() },
    data: JSON.stringify({ productId: Number(prodotto.id), quantity: 1 })
  }).done(function (data, textStatus, xhr) {
    var newCartId = xhr.getResponseHeader('X-Cart-Id');
    if (newCartId) setCartId(newCartId);
    aggiornaContatoreCarrello();
    window.alert('Aggiunto al carrello: ' + prodotto.nome + '.');
  }).fail(function (xhr) {
    var messaggio = $(xhr.responseXML).find('messaggio').first().text();
    var prodottoNonDisponibile = (xhr.status === 400 || xhr.status === 404)
      && /non disponibile|esaurit|non trovato|quantità insufficiente/i.test(messaggio);
    if (prodottoNonDisponibile) {
      prodotto.disponibilita = 'Esaurito';
      var card = pulsante ? pulsante.closest('.card-corpo') : $();
      card.find('.card-disponibilita').text('Esaurito');
      card.find('.pulsante-aggiungi-carrello').prop('disabled', true);
      $('#contenuto-modale .modale-disponibilita').text('Disponibilità: Esaurito');
      $('#contenuto-modale .pulsante-aggiungi-carrello').prop('disabled', true);
      messaggio = 'Prodotto non più disponibile: non è stato aggiunto al carrello.';
    }
    window.alert(messaggio || 'Impossibile aggiungere il prodotto al carrello. Riprova tra poco.');
  }).always(function () {
    if (pulsante && prodotto.disponibilita === 'Disponibile') pulsante.prop('disabled', false);
  });
}

function mostraNotificaCarrello(messaggio, errore) {
  var notifica = $('#notifica-carrello');
  if (!notifica.length) return;

  window.clearTimeout(timerNotificaCarrello);
  notifica.toggleClass('notifica-errore', Boolean(errore))
    .text(messaggio)
    .prop('hidden', false);

  timerNotificaCarrello = window.setTimeout(function () {
    notifica.empty().prop('hidden', true).removeClass('notifica-errore');
  }, 4500);
}

function aggiornaContatoreCarrello() {
  $.ajax({ url: cartApiBaseUrl, dataType: 'xml', headers: { 'X-Cart-Id': getCartId() } }).done(function (xml) {
    var totaleArticoli = 0;

    $(xml).find('carrello > elemento').each(function () {
      totaleArticoli += parseInt($(this).find('quantita').text(), 10) || 0;
    });

    $('#contatore-carrello').text(totaleArticoli);
  });
}

```

**Spiegazione:** `caricaProdotti()`/`caricaTutteLeCategorie()`: GET catalogo via proxy Spring, parsifica XML prodotti/categorie. `aggiungiAlCarrello()`: POST /api/cart/items con header X-Cart-Id. `aggiornaContatoreCarrello()`: GET carrello per badge. `filtraProdotti()`/`ordinaProdotti()`: ricerca e ordinamento lato client. `getCartId()`: restituisce UUID fixo single-user.

#### `index.html / carrello.html / ordini.html (frontend)`

```html
<!DOCTYPE html>
<html lang="it">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <meta name="catalog-api-base-url" content="api/catalog">
  <title>Shop404 - Catalogo</title>
  <link rel="icon" type="image/svg+xml" href="/immagini/favicon.svg">
  <link rel="stylesheet" href="css/style.css?v=20261223-3">
</head>
<body>

  <header class="site-header">
    <a href="index.html" class="logo">
      <img src="/immagini/logo.svg" alt="Shop404">
    </a>
    <h1 class="site-title">Not found? <span class="titolo-accento">Found here</span></h1>
    <a href="carrello.html" class="carrello-link">
      <img src="/immagini/carrello.svg" alt="Carrello" class="icona-carrello">
      <span id="contatore-carrello" class="contatore-carrello">0</span>
    </a>
    <a href="ordini.html" class="catalogo-link">I miei ordini</a>
  </header>

  <section class="controlli">
    <div class="barra-filtri">
      <button type="button" id="apri-categorie" class="pulsante-menu-categorie" aria-controls="sidebar-categorie" aria-expanded="false" aria-label="Apri categorie">
        <span class="icona-menu" aria-hidden="true"><span></span><span></span><span></span></span>
        <span id="categoria-selezionata">Tutte le categorie</span>
      </button>
      <div class="barra-ricerca">
        <input type="search" id="ricerca" class="campo-ricerca" placeholder="Cerca per nome, marca o descrizione..." aria-label="Cerca prodotti per nome, marca o descrizione">
        <span class="separatore-ricerca" aria-hidden="true"></span>
        <select id="ordinamento" class="selettore-ordine" aria-label="Ordina per">
          <option value="predefinito">Predefinito</option>
          <option value="nome-asc">Nome (A-Z)</option>
          <option value="nome-desc">Nome (Z-A)</option>
          <option value="prezzo-asc">Prezzo crescente</option>
          <option value="prezzo-desc">Prezzo decrescente</option>
        </select>
        <button type="button" id="azzera-filtri" class="pulsante-azzera">Azzera filtri</button>
      </div>
    </div>
  </section>

  <div id="sfondo-categorie" class="sfondo-categorie" aria-hidden="true"></div>

  <div class="contenitore">

    <aside id="sidebar-categorie" class="sidebar-categorie" aria-label="Categorie prodotti" aria-hidden="true" inert>
      <button type="button" id="chiudi-categorie" class="chiudi-categorie" aria-label="Chiudi categorie">&times;</button>
      <p class="sidebar-soprattitolo">Esplora il catalogo</p>
      <h2>Categorie</h2>
      <nav aria-label="Categorie prodotti">
        <button type="button" class="categoria-link attiva" value="" aria-current="true">Tutte le categorie</button>
      </nav>
    </aside>

    <main>

      <p id="notifica-carrello" class="notifica-carrello" role="status" aria-live="polite" aria-atomic="true" hidden></p>
      <p id="stato" class="stato" aria-live="polite">Caricamento catalogo...</p>

      <div id="elenco-prodotti" class="griglia-prodotti"></div>

    </main>

  </div>

  <footer class="site-footer">
    <div class="footer-contenuto">
      <div>
        <img src="/immagini/logo.svg" alt="Shop404" class="footer-logo">
        <p class="footer-frase">Not found? Found here.</p>
        <p class="footer-testo">Oggetti scelti con cura per chi cerca qualcosa che non si trova altrove.</p>
      </div>
      <div>
        <h2 class="footer-titolo">Collegamenti</h2>
        <ul class="footer-lista">
          <li><a href="index.html">Catalogo</a></li>
          <li><a href="carrello.html">Carrello</a></li>
        </ul>
      </div>
      <div>
        <h2 class="footer-titolo">Contatti</h2>
        <ul class="footer-lista">
          <li>info@shop404.invalid</li>
          <li>+39 XX XXX XXXX</li>
        </ul>
      </div>
    </div>
    <div class="footer-basso">
      <p>&copy; 2026 Shop404. Tutti i diritti riservati.</p>
    </div>
  </footer>

  <div id="modale-prodotto" class="modale">
    <div class="modale-sfondo"></div>
    <div class="modale-finestra" role="dialog" aria-modal="true" aria-labelledby="modale-titolo">
      <button type="button" id="chiudi-modale" class="modale-chiudi" aria-label="Chiudi">&times;</button>
      <div id="contenuto-modale" class="modale-contenuto"></div>
    </div>
  </div>

  <script src="https://code.jquery.com/jquery-3.7.1.min.js"></script>
  <script src="js/prodotti.js?v=20261224-1428"></script>
</body>
</html>

```

**Spiegazione:** Pagine HTML del frontend: index.html (catalogo con sidebar categorie, griglia prodotti, modale dettaglio), carrello.html (tabella carrello con quantity controls e checkout), ordini.html (storico ordini con pulsante riaggiunta al carrello). Ognuna include jQuery e gli script JS correspondingi.

#### `conferma.js (frontend)`

```javascript
$(function () {
  var apiBaseUrl = ($('meta[name="catalog-api-base-url"]').attr('content') || 'http://localhost:8080/api/catalog').replace(/\/catalog\/?$/, '');
  var id = new URLSearchParams(window.location.search).get('id');
  var dati = sessionStorage.getItem('shop404-last-order');
  sessionStorage.removeItem('shop404-last-order');

  if (dati) {
    try {
      var doc = new DOMParser().parseFromString(dati, 'application/xml');
      var radice = doc.documentElement;
      if (radice && radice.nodeName === 'ordine' && !doc.getElementsByTagName('parsererror').length
          && (!id || id === radice.getAttribute('id'))) {
        id = radice.getAttribute('id');
        mostraOrdine(radice);
        return;
      }
    } catch (e) {
      // Si passa al caricamento dal backend.
    }
  }

  if (!id) {
    mostraErroreConferma('Ordine non disponibile.');
    return;
  }

  $.get(apiBaseUrl + '/orders/' + encodeURIComponent(id), function (xml) {
    var ordine = $(xml).find('ordine').first();
    if (!ordine.length) {
      mostraErroreConferma('Ordine non disponibile.');
      return;
    }
    mostraOrdine(ordine[0]);
  }, 'xml').fail(function (xhr) {
    var messaggio = $(xhr.responseXML).find('messaggio').first().text();
    mostraErroreConferma(messaggio || 'Ordine non disponibile.');
  });
});

function mostraOrdine(ordine) {
  var contenitore = $('#conferma-ordine').empty().removeClass('conferma-errore');
  var totale = Number($(ordine).find('totale').first().text());
  $('<p>').addClass('conferma-esito').text('Grazie per il tuo acquisto!').appendTo(contenitore);
  $('<p>').addClass('conferma-numero')
    .text('Il tuo ordine è stato registrato correttamente.')
    .appendTo(contenitore);

  var riepilogo = $('<div>').addClass('conferma-totale').appendTo(contenitore);
  $('<span>').text('Totale ordine').appendTo(riepilogo);
  $('<strong>').text(formattaPrezzoConferma(totale)).appendTo(riepilogo);

  var elementi = $(ordine).find('elementi > elemento');
  if (elementi.length) {
    var prodotti = $('<section>').addClass('conferma-prodotti').appendTo(contenitore);
    $('<h2>').text('Prodotti acquistati').appendTo(prodotti);
    var elenco = $('<ul>').addClass('conferma-elementi').appendTo(prodotti);
    elementi.each(function () {
      var elemento = $(this);
      var nome = elemento.find('nome').first().text().trim();
      var quantita = elemento.find('quantita').first().text().trim();
      var subtotale = Number(elemento.find('subtotale').text());
      var riga = $('<li>').addClass('conferma-elemento').appendTo(elenco);
      var descrizione = $('<div>').addClass('conferma-prodotto-info').appendTo(riga);
      $('<strong>').text(nome || 'Prodotto').appendTo(descrizione);
      $('<span>').text('Quantità: ' + (quantita || '—')).appendTo(descrizione);
      $('<strong>').addClass('conferma-subtotale')
        .text(formattaPrezzoConferma(subtotale))
        .appendTo(riga);
    });
  } else {
    $('<p>').addClass('conferma-senza-prodotti')
      .text('I dettagli dei prodotti non sono disponibili.')
      .appendTo(contenitore);
  }
}

function mostraErroreConferma(messaggio) {
  $('#conferma-ordine').empty().addClass('conferma-errore').text(messaggio);
}

function formattaPrezzoConferma(valore) {
  return Number(valore || 0).toLocaleString('it-IT', { style: 'currency', currency: 'EUR' });
}

```

**Spiegazione:** Legge l'ordine dall'output del checkout (sessionStorage) e renderizza la pagina di conferma ordine.

#### `CartXmlService.java + impl`

```java
package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.CartResponse;

/** XML serialization contract for carts. */
public interface CartXmlService {
    String toXml(CartResponse cart);
}

```

**Spiegazione:** Interfaccia e implementazione (`CartXmlServiceImpl`) per serializzare il `CartResponse` in XML JAXB (root `carrello` con elementi `elemento`).

#### `CartXmlServiceImpl.java`

```java
package com.shop404.cartorders.service.impl;

import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.service.CartXmlService;
import com.shop404.cartorders.xml.CartXml;
import com.shop404.cartorders.xml.JaxbXmlCodec;
import org.springframework.stereotype.Service;

@Service
public class CartXmlServiceImpl implements CartXmlService {
    @Override
    public String toXml(CartResponse cart) {
        return JaxbXmlCodec.marshal(new CartXml(cart));
    }
}

```

**Spiegazione:** Implementazione del codec XML del carrello باستخدام classi JAXB `CartXml`.

#### `ProductCatalogClient.java`

```java
package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.request.StockReservation;
import com.shop404.cartorders.dto.response.CatalogImage;
import java.util.List;

public interface ProductCatalogClient {
    String getRandomProductsXml(String category, int limit);
    String getProductXml(long productId);
    String getCategoriesXml();
    CatalogImage getImage(String imageName);
    void reserveStock(List<StockReservation> reservations);
    void releaseStock(List<StockReservation> reservations);
}

```

**Spiegazione:** Interfaccia del client verso il catalogo: `getRandomProductsXml`, `getProductXml`, `getCategoriesXml`, `getImage`, `reserveStock`, `releaseStock`.

---

## Appendice: File aggiunti e pagine HTML


#### `XmlResponses.java (nuovo helper condivisa)`

```java
package com.shop404.cartorders.controller;

import com.shop404.cartorders.xml.JaxbXmlCodec;
import org.springframework.http.ResponseEntity;

/** Helper condiviso per costruire risposte HTTP XML. */
public final class XmlResponses {
    private XmlResponses() { }

    public static ResponseEntity<String> ok(String body) {
        return ResponseEntity.ok().contentType(JaxbXmlCodec.APPLICATION_XML_UTF8).body(body);
    }
}

```

**Spiegazione:** Helper statico condiviso per costruire risposte HTTP 200 con content type XML UTF-8. Usato da CartController e CatalogProxyController al posto dei metodi `xml()` duplicati.

#### `index.html`

```html
<!DOCTYPE html>
<html lang="it">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <meta name="catalog-api-base-url" content="api/catalog">
  <title>Shop404 - Catalogo</title>
  <link rel="icon" type="image/svg+xml" href="/immagini/favicon.svg">
  <link rel="stylesheet" href="css/style.css?v=20261223-3">
</head>
<body>

  <header class="site-header">
    <a href="index.html" class="logo">
      <img src="/immagini/logo.svg" alt="Shop404">
    </a>
    <h1 class="site-title">Not found? <span class="titolo-accento">Found here</span></h1>
    <a href="carrello.html" class="carrello-link">
      <img src="/immagini/carrello.svg" alt="Carrello" class="icona-carrello">
      <span id="contatore-carrello" class="contatore-carrello">0</span>
    </a>
    <a href="ordini.html" class="catalogo-link">I miei ordini</a>
  </header>

  <section class="controlli">
    <div class="barra-filtri">
      <button type="button" id="apri-categorie" class="pulsante-menu-categorie" aria-controls="sidebar-categorie" aria-expanded="false" aria-label="Apri categorie">
        <span class="icona-menu" aria-hidden="true"><span></span><span></span><span></span></span>
        <span id="categoria-selezionata">Tutte le categorie</span>
      </button>
      <div class="barra-ricerca">
        <input type="search" id="ricerca" class="campo-ricerca" placeholder="Cerca per nome, marca o descrizione..." aria-label="Cerca prodotti per nome, marca o descrizione">
        <span class="separatore-ricerca" aria-hidden="true"></span>
        <select id="ordinamento" class="selettore-ordine" aria-label="Ordina per">
          <option value="predefinito">Predefinito</option>
          <option value="nome-asc">Nome (A-Z)</option>
          <option value="nome-desc">Nome (Z-A)</option>
          <option value="prezzo-asc">Prezzo crescente</option>
          <option value="prezzo-desc">Prezzo decrescente</option>
        </select>
        <button type="button" id="azzera-filtri" class="pulsante-azzera">Azzera filtri</button>
      </div>
    </div>
  </section>

  <div id="sfondo-categorie" class="sfondo-categorie" aria-hidden="true"></div>

  <div class="contenitore">

    <aside id="sidebar-categorie" class="sidebar-categorie" aria-label="Categorie prodotti" aria-hidden="true" inert>
      <button type="button" id="chiudi-categorie" class="chiudi-categorie" aria-label="Chiudi categorie">&times;</button>
      <p class="sidebar-soprattitolo">Esplora il catalogo</p>
      <h2>Categorie</h2>
      <nav aria-label="Categorie prodotti">
        <button type="button" class="categoria-link attiva" value="" aria-current="true">Tutte le categorie</button>
      </nav>
    </aside>

    <main>

      <p id="notifica-carrello" class="notifica-carrello" role="status" aria-live="polite" aria-atomic="true" hidden></p>
      <p id="stato" class="stato" aria-live="polite">Caricamento catalogo...</p>

      <div id="elenco-prodotti" class="griglia-prodotti"></div>

    </main>

  </div>

  <footer class="site-footer">
    <div class="footer-contenuto">
      <div>
        <img src="/immagini/logo.svg" alt="Shop404" class="footer-logo">
        <p class="footer-frase">Not found? Found here.</p>
        <p class="footer-testo">Oggetti scelti con cura per chi cerca qualcosa che non si trova altrove.</p>
      </div>
      <div>
        <h2 class="footer-titolo">Collegamenti</h2>
        <ul class="footer-lista">
          <li><a href="index.html">Catalogo</a></li>
          <li><a href="carrello.html">Carrello</a></li>
        </ul>
      </div>
      <div>
        <h2 class="footer-titolo">Contatti</h2>
        <ul class="footer-lista">
          <li>info@shop404.invalid</li>
          <li>+39 XX XXX XXXX</li>
        </ul>
      </div>
    </div>
    <div class="footer-basso">
      <p>&copy; 2026 Shop404. Tutti i diritti riservati.</p>
    </div>
  </footer>

  <div id="modale-prodotto" class="modale">
    <div class="modale-sfondo"></div>
    <div class="modale-finestra" role="dialog" aria-modal="true" aria-labelledby="modale-titolo">
      <button type="button" id="chiudi-modale" class="modale-chiudi" aria-label="Chiudi">&times;</button>
      <div id="contenuto-modale" class="modale-contenuto"></div>
    </div>
  </div>

  <script src="https://code.jquery.com/jquery-3.7.1.min.js"></script>
  <script src="js/prodotti.js?v=20261224-1428"></script>
</body>
</html>

```

**Spiegazione:** Pagina principale del catalogo: header con logo, titolo, icona carrello con contatore e link ordini; sidebar categorie; griglia prodotti con card; modale dettaglio prodotto.

#### `carrello.html`

```html
<!DOCTYPE html>
<html lang="it">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <meta name="catalog-api-base-url" content="api/catalog">
  <title>Shop404 - Carrello</title>
  <link rel="icon" type="image/svg+xml" href="/immagini/favicon.svg">
  <link rel="stylesheet" href="css/style.css?v=20261223-3">
</head>
<body>

  <header class="site-header">
    <a href="index.html" class="logo">
      <img src="/immagini/logo.svg" alt="Shop404">
    </a>
    <h1 class="site-title">Carrello</h1>
    <a href="index.html" class="catalogo-link"><span aria-hidden="true">←</span> Torna al catalogo</a>
  </header>

  <main class="contenitore">

    <p id="notifica-carrello" class="notifica-carrello" role="status" aria-live="polite" aria-atomic="true" hidden></p>
    <div id="contenuto-carrello"></div>

    <section id="checkout-panel" class="checkout-panel" aria-labelledby="checkout-title" hidden>
      <div class="checkout-intestazione">
        <p class="checkout-soprattitolo">Checkout</p>
        <h2 id="checkout-title">Riepilogo ordine</h2>
        <p>Controlla il totale e conferma per registrare il tuo acquisto.</p>
      </div>
      <div id="totale-carrello" class="totale" aria-live="polite"></div>
      <button id="checkout" type="button" class="pulsante checkout-button">Concludi ordine</button>
      <p id="checkout-messaggio" class="checkout-messaggio" role="status" aria-live="polite" hidden></p>
      <p class="checkout-nota">L’ordine verrà associato al tuo carrello e potrai consultarlo nello storico.</p>
    </section>

  </main>

  <footer class="site-footer">
    <div class="footer-contenuto">
      <div>
        <img src="/immagini/logo.svg" alt="Shop404" class="footer-logo">
        <p class="footer-frase">Not found? Found here.</p>
        <p class="footer-testo">Oggetti scelti con cura per chi cerca qualcosa che non si trova altrove.</p>
      </div>
      <div>
        <h2 class="footer-titolo">Collegamenti</h2>
        <ul class="footer-lista">
          <li><a href="index.html">Catalogo</a></li>
          <li><a href="carrello.html">Carrello</a></li>
        </ul>
      </div>
      <div>
        <h2 class="footer-titolo">Contatti</h2>
        <ul class="footer-lista">
          <li>info@shop404.invalid</li>
          <li>+39 XX XXX XXXX</li>
        </ul>
      </div>
    </div>
    <div class="footer-basso">
      <p>&copy; 2026 Shop404. Tutti i diritti riservati.</p>
    </div>
  </footer>

  <script src="https://code.jquery.com/jquery-3.7.1.min.js"></script>
  <script src="js/prodotti.js?v=20261224-1428"></script>
  <script src="js/carrello.js?v=20261224-1428"></script>
  <script src="js/checkout.js?v=20261224-1428"></script>
</body>
</html>

```

**Spiegazione:** Pagina carrello: header, tabella articoli con controlli quantità (+/-/aggiorna), pulsante rimuovi, totale, pannello checkout.

#### `ordini.html`

```html
<!DOCTYPE html>
<html lang="it">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <meta name="catalog-api-base-url" content="api/catalog">
  <title>Shop404 - Storico ordini</title>
  <link rel="icon" type="image/svg+xml" href="/immagini/favicon.svg">
  <link rel="stylesheet" href="css/style.css?v=20261223-4">
</head>
<body>
  <header class="site-header">
    <a href="index.html" class="logo" aria-label="Shop404, torna al catalogo">
      <img src="/immagini/logo.svg" alt="Shop404">
    </a>
    <h1 class="site-title">I miei ordini</h1>
    <a href="carrello.html" class="carrello-link" aria-label="Vai al carrello">
      <img src="/immagini/carrello.svg" alt="Carrello" class="icona-carrello">
      <span id="contatore-carrello" class="contatore-carrello">0</span>
    </a>
    <a href="index.html" class="catalogo-link"><span aria-hidden="true">←</span> Torna al catalogo</a>
  </header>

  <main class="contenitore ordini-pagina">
    <div class="ordini-intestazione">
      <div>
        <p class="ordini-soprattitolo">Area personale</p>
        <h2>Storico ordini</h2>
        <p class="ordini-descrizione">Consulta i tuoi acquisti e aggiungi di nuovo al carrello i prodotti che preferisci.</p>
      </div>
    </div>

    <p id="stato-ordini" class="stato ordini-stato" role="status" aria-live="polite">Caricamento dello storico ordini...</p>
    <div id="elenco-ordini" class="elenco-ordini"></div>
  </main>

  <footer class="site-footer">
    <div class="footer-contenuto">
      <div>
        <img src="/immagini/logo.svg" alt="Shop404" class="footer-logo">
        <p class="footer-frase">Not found? Found here.</p>
        <p class="footer-testo">Oggetti scelti con cura per chi cerca qualcosa che non si trova altrove.</p>
      </div>
      <div>
        <h2 class="footer-titolo">Collegamenti</h2>
        <ul class="footer-lista">
          <li><a href="index.html">Catalogo</a></li>
          <li><a href="carrello.html">Carrello</a></li>
        </ul>
      </div>
      <div>
        <h2 class="footer-titolo">Contatti</h2>
        <ul class="footer-lista">
          <li>info@shop404.invalid</li>
          <li>+39 XX XXX XXXX</li>
        </ul>
      </div>
    </div>
    <div class="footer-basso">
      <p>&copy; 2026 Shop404. Tutti i diritti riservati.</p>
    </div>
  </footer>

  <script src="https://code.jquery.com/jquery-3.7.1.min.js"></script>
  <script src="js/ordini.js?v=20261224-1826"></script>
</body>
</html>

```

**Spiegazione:** Pagina storico ordini: header con icona carrello, lista card ordine con dettagli prodotti e pulsante 'Aggiungi al carrello'.

#### `conferma.html`

```html
<!DOCTYPE html>
<html lang="it">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <meta name="catalog-api-base-url" content="api/catalog">
  <title>Shop404 - Ordine confermato</title>
  <link rel="icon" type="image/svg+xml" href="/immagini/favicon.svg">
  <link rel="stylesheet" href="css/style.css?v=20261223-9">
</head>
<body>
  <header class="site-header">
    <a href="index.html" class="logo">
      <img src="/immagini/logo.svg" alt="Shop404">
    </a>
    <h1 class="site-title">Ordine confermato</h1>
    <a href="index.html" class="catalogo-link"><span aria-hidden="true">←</span> Torna al catalogo</a>
  </header>

  <main class="contenitore conferma-pagina">
    <section id="conferma-ordine" class="conferma-card" role="status" aria-live="polite" aria-atomic="true">
      Caricamento conferma...
    </section>
  </main>

  <footer class="site-footer">
    <div class="footer-contenuto">
      <div>
        <img src="/immagini/logo.svg" alt="Shop404" class="footer-logo">
        <p class="footer-frase">Not found? Found here.</p>
        <p class="footer-testo">Oggetti scelti con cura per chi cerca qualcosa che non si trova altrove.</p>
      </div>
      <div>
        <h2 class="footer-titolo">Collegamenti</h2>
        <ul class="footer-lista">
          <li><a href="index.html">Catalogo</a></li>
          <li><a href="carrello.html">Carrello</a></li>
        </ul>
      </div>
      <div>
        <h2 class="footer-titolo">Contatti</h2>
        <ul class="footer-lista">
          <li>info@shop404.invalid</li>
          <li>+39 XX XXX XXXX</li>
        </ul>
      </div>
    </div>
    <div class="footer-basso">
      <p>&copy; 2026 Shop404. Tutti i diritti riservati.</p>
    </div>
  </footer>

  <script src="https://code.jquery.com/jquery-3.7.1.min.js"></script>
  <script src="js/conferma.js?v=20261224-1428"></script>
</body>
</html>

```

**Spiegazione:** Pagina di conferma ordine dopo il checkout.

---

## Nota sulle modifiche applicate (2026-12-24)

I seguenti file sono stati modificati o reformattati dopo la generazione di questo documento:
- `OrderController.java`: uniformato `allowCredentials` a `"false"`
- `CartController.java`: helper `xml()` rimosso, usato `XmlResponses.ok()`
- `CatalogProxyController.java`: reformattato, usato `XmlResponses.ok()`
- `XmlResponses.java`: nuovo helper condiviso per risposte XML
- Entity `Cart`, `CartItem`, `Order`, `OrderItem`, `User`: reformattate in stile standard
- Repository `CartRepository`, `OrderRepository`: reformattati con import specifici
- DTO response/request: reformattati
- Eccezioni `NotFoundException`, `CatalogUnavailableException`: reformattate

Il codice sorgente attuale è nella cartella `src/main` del progetto.
