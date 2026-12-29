# Shop404 - servizio carrello e ordini (Spring Boot)

Servizio Spring Boot 4.0.0 (Java 17, Maven JAR) che gestisce carrello, checkout e storico ordini su un database MySQL dedicato (`shop404_cart_orders`) e serve la UI Shop404. Il catalogo resta un servizio Jakarta separato (`shop-product-catalog`): questo servizio comunica con esso solo via HTTP tramite `WebClient`, senza accedere al database o al filesystem del catalogo.

## Architettura

- `controller`: `CartController` (`/api/cart`), `CheckoutController` (`/api/checkout`), `OrderController` (`/api/orders`), `CatalogProxyController` (`/api/catalog/...`).
- `service` / `service.impl`: contratti e implementazioni di carrello, checkout, ordini, XML e client catalogo (`ProductCatalogClientImpl` usa `WebClient` con timeout da configurazione).
- `service.CurrentUserProvider`: risolve l'utente corrente in un unico punto sostituibile (oggi configurazione, in futuro autenticazione).
- `repository`: repository Spring Data JPA; `entity`: `Cart`, `CartItem`, `Order`, `OrderItem`, `User` (mappatura JPA con validazione dello schema).
- `xml`: DTO JAXB e codec per serializzare carrello/ordini e leggere le risposte prodotto; il parser StAX disabilita DTD ed entità esterne. `exception.ApiExceptionHandler` genera gli errori XML con JAXB. I DTO XML restano separati dalle entity JPA.
- `static`: frontend del progetto (pagine HTML, CSS, JS, XSD e grafiche UI SVG); le immagini prodotto sono caricate direttamente dal servizio Jakarta.

Non è previsto login cliente né registrazione. Il modello resta predisposto per la multiutenza: esiste un solo utente logico provvisorio (`id=1`, senza credenziali); carrelli e ordini hanno `user_id`; gli ordini referenciano il `cart_id` del carrello d'origine. Lo storico ordini è globale in questo rilascio.

## Configurazione

`src/main/resources/application.properties`:

- `server.port=8080`; UI e API Spring sono su `http://localhost:8080/`.
- `spring.datasource.url`, `username`, `password`: sovrascrivibili con `SHOP404_ORDERS_DB_URL`, `SHOP404_ORDERS_DB_USER`, `SHOP404_ORDERS_DB_PASSWORD`. I valori predefiniti sono quelli dello stack locale (`127.0.0.1:3307`, `connectionTimeZone=Europe/Rome`); in ambienti diversi vanno impostati tramite variabili d'ambiente.
- `catalog.base-url`: sovrascrivibile con `SHOP404_CATALOG_BASE_URL` (predefinito `http://127.0.0.1:8081/shop404-product-catalog`); `catalog.connect-timeout=3s`, `catalog.read-timeout=5s`.
- `SHOP404_CATALOG_INTERNAL_TOKEN`: segreto condiviso con il servizio Jakarta, inviato solo per la prenotazione atomica delle quantità in checkout. Lo script locale lo genera e lo conserva in `.local/local-secrets.properties`; in altri ambienti va configurato identico per entrambi i servizi.
- Le pagine statiche non definiscono `catalog-image-base-url`: `prodotti.js` usa come fallback `window.location.origin + '/images'`, servito da `CatalogImageProxyController` (`/images/{imageName}` e `/api/catalog/images/{imageName}`) che inoltra le immagini a Jakarta. Per puntare direttamente a Jakarta si può impostare il meta `catalog-image-base-url`.
- `spring.jpa.hibernate.ddl-auto=validate`, `spring.sql.init.mode=always`: all'avvio esegue `schema.sql` e verifica che lo schema MySQL corrisponda alle entity.
- `shop404.frontend.origin=http://localhost:8080`: origine ammessa per CORS senza credenziali (`allowCredentials=false`); la UI integrata usa la stessa origine.
- `shop404.user.id`: id dell'utente logico corrente (default `1`, senza login); in futuro sarà sostituito dalla risoluzione via autenticazione/sessione.

Per un'altra installazione MySQL: eseguire `src/main/resources/database/mysql-admin-setup.sql` come amministratore (sostituendo la password segnaposto), poi `src/main/resources/schema.sql`. Per un database esistente creato con una versione precedente, eseguire `src/main/resources/database/migration-rm-anonymous-key.sql` per rimuovere `anonymous_key` e aggiungere `cart_id` agli ordini. Le credenziali reali non sono nel codice Java.

## API

Tutte le API rispondono XML (`application/xml; charset=UTF-8`) salvo gli errori di richiesta non XML, che usano anch'essi `<errore><messaggio>...</messaggio></errore>`.

Carrello:

- `GET /api/cart`: restituisce il carrello attivo dell'utente corrente; al primo accesso ne crea uno con id generato dal database. Nessun cookie o header identificativo è atteso dal client.
- `POST /api/cart/items` con JSON `{"productId": 2, "quantity": 1}`: aggiunge/incrementa il prodotto dopo averne letto il dettaglio dal catalogo via WebClient; restituisce il carrello XML. Prodotto inesistente/disattivato: `404`; dati non validi: `400`; catalogo non raggiungibile: `503`.
- `PUT /api/cart/items/{productId}` con JSON `{"quantity": 3}`: aggiorna la quantità (`>=1`); `404` se il prodotto non è nel carrello.
- `DELETE /api/cart/items/{productId}`: rimuove la riga (`204`); `404` se assente.
- `POST /api/checkout`: ricontrolla via Jakarta la disponibilità e prenota in modo atomico le quantità di tutte le righe. Se un prodotto è disattivato, esaurito o ha stock insufficiente, il catalogo annulla l'intera prenotazione e Spring blocca il checkout con `400`, lasciando le righe nel carrello. Se un prezzo è cambiato rispetto all'ultimo aggiornamento del carrello, risponde `409` con `<codice>PREZZI_MODIFICATI</codice>`, `<totalePrecedente>`, `<totaleAttuale>` e `<variazione>` per prodotto: il frontend avvisa l'utente e chiede conferma, ritentando con `?accettaModifichePrezzo=true` se conferma. Se la prenotazione riesce, crea ordine e righe con snapshot di nome, prezzo unitario, immagine, quantità e subtotale, svuota il carrello, lo marca `CHECKED_OUT`, crea un nuovo carrello attivo e restituisce l'ordine XML.

Ordini:

- `GET /api/orders`: storico globale in XML (`<ordini>` con un `<ordine id="...">` per ordine, dal più recente).
- `GET /api/orders/{id}`: dettaglio XML di un ordine; `404` se inesistente, `400` se l'id non è numerico.

Proxy catalogo:

- `GET /api/catalog/categories`, `/api/catalog/products/random?category=...&limit=...`, `/api/catalog/products/{id}`: inoltrano via WebClient le API XML del catalogo, mantenendo status e messaggi (`400`/`404`/`405`/`503`).

Altri errori gestiti: `409` per prezzi modificati in attesa di conferma, `400` per JSON malformato/parametri non validi/tipo errato, `404` per risorse o route inesistenti, `405` per metodo non supportato, `406` per `Accept` non supportato, `415` per `Content-Type` non supportato, `503` per catalogo non disponibile, `500` generico senza dettagli interni. Il frontend mostra i messaggi del server nei casi di errore (catalogo non disponibile, quantità non valida, prodotti non disponibili, ecc.).

Formato XML del carrello (validabile con `static/xml/carrello.xsd`): `<carrello>` con `<elemento>` contenenti `idProdotto`, `nome`, `prezzoUnitario`, `quantita`, `immagine`, `disponibile`. Gli ordini usano un formato analogo con `data`, `stato`, `totale`, `<elementi>` e, per riga, anche `subtotale`.

Le API mantengono gli stessi nomi di elementi e attributi: JAXB serializza DTO XML dedicati e deserializza le risposte del catalogo, senza associare XML o annotazioni alle entity persistenti.

## Build, test e avvio locale

- Build e test: `.\mvnw.cmd clean package` (8 classi di test: 18 unitari Mockito/JAXB più `contextLoads` che richiede MySQL locale). Produce `target/shop404-cart-orders-0.0.1-SNAPSHOT.jar`.
- Avvio locale completo: da `..\shop-product-catalog` eseguire `.\start-local.ps1` (oppure `.\start-local.ps1 -Build`). Lo script avvia MySQL locale sulla porta 3307 con i due schemi separati, Tomcat 11 per il catalogo sulla 8081 e questo servizio sulla 8080, e verifica DB, API e UI.
- UI: `http://127.0.0.1:8080/` (catalogo, carrello, checkout, conferma, storico ordini); gli asset canonici sono inclusi in `src/main/resources/static`.
