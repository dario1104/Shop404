# Shop404 - servizio carrello e ordini (Spring Boot)

Servizio Spring Boot 4.0.0 (Java 17, Maven JAR) che gestisce carrello, checkout e storico ordini su un database MySQL dedicato (`shop404_cart_orders`) e serve la UI Shop404. Il catalogo resta un servizio Jakarta separato (`shop-product-catalog`): questo servizio comunica con esso solo via HTTP tramite `WebClient`, senza accedere al database o al filesystem del catalogo.

## Architettura

- `controller`: `CartController` (`/api/cart`), `CheckoutController` (`/api/checkout`), `OrderController` (`/api/orders`), `CatalogProxyController` (`/api/catalog/...`).
- `service` / `service.impl`: contratti e implementazioni di carrello, checkout, ordini, XML e client catalogo (`ProductCatalogClientImpl` usa `WebClient` con timeout da configurazione).
- `repository`: repository Spring Data JPA; `entity`: `Cart`, `CartItem`, `Order`, `OrderItem`, `User`.
- `xml`: DTO JAXB e codec per serializzare carrello/ordini e leggere le risposte prodotto; i DTO XML restano separati dalle entity JPA.
- `static`: frontend del progetto. Le immagini prodotto sono caricate dal servizio Catalog.

Non è previsto login cliente né registrazione. Per questa versione esiste un solo utente logico provvisorio (`id=1`, senza credenziali) e un solo carrello attivo condiviso e persistente, associato a tale utente. Non vengono usati identificativi anonimi, UUID del carrello, cookie di sessione o autenticazione cliente. Il modello mantiene `user_id` per poter associare carrelli e ordini a utenti distinti in una futura evoluzione multiutente. Lo storico ordini è globale in questo rilascio.

## Configurazione

`src/main/resources/application.properties`:

- `server.port=8080`; UI e API Spring sono su `http://localhost:8080/`.
- `spring.datasource.url`, `username`, `password`: sovrascrivibili con `SHOP404_ORDERS_DB_URL`, `SHOP404_ORDERS_DB_USER`, `SHOP404_ORDERS_DB_PASSWORD`.
- `catalog.base-url`: sovrascrivibile con `SHOP404_CATALOG_BASE_URL`; `catalog.connect-timeout=3s`, `catalog.read-timeout=5s`.
- `SHOP404_CATALOG_INTERNAL_TOKEN`: segreto condiviso con il servizio Jakarta, usato per la prenotazione atomica delle quantità in checkout.
- `spring.jpa.hibernate.ddl-auto=validate`, `spring.sql.init.mode=always`: all'avvio esegue `schema.sql` e verifica che lo schema MySQL corrisponda alle entity.
- `shop404.frontend.origin=http://localhost:8080`: origine ammessa per CORS. Non sono richieste credenziali cross-origin per il carrello.

Per un'altra installazione MySQL: eseguire `database/mysql-admin-setup.sql` come amministratore (sostituendo la password segnaposto), poi `src/main/resources/schema.sql`. Per un database creato con la precedente versione anonima, fare prima un backup ed eseguire una sola volta `database/migrations/2026-12-24-remove-anonymous-cart.sql`; lo script consolida i carrelli attivi dell'utente logico 1 e rimuove le colonne e gli indici UUID.

## API

Le API rispondono XML (`application/xml; charset=UTF-8`) salvo gli input JSON richiesti per aggiunta e aggiornamento del carrello.

Carrello unico:
- `GET /api/cart`: restituisce il carrello attivo; se non esiste ancora, viene creato per l'utente logico unico.
- `POST /api/cart/items` con JSON `{"productId": 2, "quantity": 1}`: aggiunge/incrementa il prodotto dopo averne letto il dettaglio dal catalogo via WebClient.
- `PUT /api/cart/items/{productId}` con JSON `{"quantity": 3}`: aggiorna la quantità.
- `DELETE /api/cart/items/{productId}`: rimuove la riga (`204`).

Checkout:
- `POST /api/checkout`: ricontrolla disponibilità e prenota in modo atomico le quantità. Se la prenotazione riesce, crea ordine e righe con snapshot di nome, prezzo, immagine e quantità, chiude il carrello corrente e crea un nuovo carrello attivo vuoto. Non usa cookie o identificativi client.

Ordini:
- `GET /api/orders`: storico globale in XML, dal più recente.
- `GET /api/orders/{id}`: dettaglio XML di un ordine.

Proxy catalogo:
- `GET /api/catalog/categories`, `/api/catalog/products/random?category=...&limit=...`, `/api/catalog/products/{id}`: inoltrano via WebClient le API XML del catalogo.

Il formato XML del carrello è validabile con `static/xml/carrello.xsd`. Gli ordini usano un formato analogo con data, stato, totale ed elementi acquistati.

## Build, test e avvio locale

- Build e test: `.\\mvnw.cmd clean package`.
- Avvio locale completo: seguire lo script `start-local.ps1` del progetto.
- UI: `http://127.0.0.1:8080/`.
