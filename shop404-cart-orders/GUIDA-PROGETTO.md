# Guida al progetto Shop404 - WSDA Assignment 2

Questa guida descrive **solo** i due progetti applicativi dell'Assignment:

- `shop404-cart-orders`: applicazione Spring Boot per catalogo visualizzato, carrello, checkout e ordini.
- `shop-product-catalog`: servizio Jakarta Servlet/JSP che conserva e amministra il catalogo prodotti.

La cartella `frontend` separata e gli altri progetti/esempi del workspace non fanno parte del perimetro qui documentato. La UI utilizzata dal progetto è quella inclusa nelle risorse statiche di Spring Boot.

## Indice

1. [Architettura in breve](#1-architettura-in-breve)
2. [Avvio, configurazione e verifica](#2-avvio-configurazione-e-verifica)
3. [Flussi applicativi](#3-flussi-applicativi)
4. [API e formati](#4-api-e-formati)
5. [Persistenza e modello dati](#5-persistenza-e-modello-dati)
6. [Mappa file Spring Boot](#6-mappa-file-spring-boot)
7. [Mappa file Jakarta EE](#7-mappa-file-jakarta-ee)
8. [Come seguire una richiesta](#8-come-seguire-una-richiesta-nel-codice)
9. [Note di comportamento](#9-note-di-comportamento-da-ricordare)
10. [Contenuto dei file nel dettaglio](#10-cosa-contiene-dettaglio-file-per-file)
11. [Strumenti e dipendenze](#11-strumenti-e-dipendenze)
12. [File locali e artefatti](#12-file-locali-e-artefatti-generati)

## 1. Architettura in breve

```text
Browser
  │
  ├── HTML / CSS / JavaScript serviti da Spring Boot :8080
  │      ├── API carrello e ordini (XML; alcune richieste di modifica in JSON)
  │      └── proxy HTTP /api/catalog/*
  │                    │
  │                    │ WebClient, HTTP + XML
  │                    ▼
  └────────────── Jakarta EE / Tomcat :8081
                         ├── API pubbliche catalogo (XML)
                         ├── immagini HTTP
                         └── console amministratore JSP

        Spring DB: shop404_cart_orders
        Catalog DB: shop404_product_catalog
```

Le applicazioni hanno database distinti e **non accedono direttamente ai dati o ai file dell'altra**. Spring usa `WebClient` per ottenere prodotti e categorie dal catalogo; il browser carica le immagini direttamente dall'endpoint HTTP Jakarta `/images/{filename}`.

Non esistono login, registrazione o account cliente. Nel database Spring c'è un utente logico iniziale `id=1` a cui vengono associati carrelli e ordini; UUID anonimi e `user_id` preparano il modello per una futura evoluzione multiutente. Lo storico attuale è globale.

## 2. Avvio, configurazione e verifica

### Avvio locale integrato

Dalla cartella `shop-product-catalog`, eseguire in PowerShell:

```powershell
.\start-local.ps1
```

Per richiedere la ricompilazione degli artefatti:

```powershell
.\start-local.ps1 -Build
```

Lo script usa l'ambiente locale predisposto: MySQL con i due schemi separati sulla porta `3307`, Tomcat 11 per il WAR e Spring Boot per il JAR. L'avvio richiede i file di configurazione locali indicati nel README del catalogo; contengono impostazioni/segreti di sviluppo e non vanno pubblicati. Nello script corrente i percorsi predefiniti sono Windows-specifici: MySQL Server 8 sotto `C:\Program Files\MySQL\MySQL Server 8.0`, Tomcat 11.0.29 sotto `.local` e, se `JAVA_HOME` non è impostata, JDK sotto `C:\Program Files\Java\jdk-27`. Su un'altra macchina vanno adattati o va impostato `JAVA_HOME` a un JDK valido. I POM compilano comunque con `release 17`.

Indirizzi previsti:

- Interfaccia Shop404 e API Spring Boot: `http://127.0.0.1:8080/`
- Context Jakarta EE (API/admin): `http://127.0.0.1:8081/shop404-product-catalog/`
- Login amministratore: `http://127.0.0.1:8081/shop404-product-catalog/admin/login`
- Verifica DB catalogo: `http://127.0.0.1:8081/shop404-product-catalog/health/db`

Per compilare/testare separatamente un progetto, posizionarsi nella sua cartella ed eseguire `.\mvnw.cmd clean package`. Spring produce un JAR; il catalogo produce un WAR per Tomcat 11.

### Configurazione Spring

`src/main/resources/application.properties` imposta la porta `8080`, il datasource Spring, il controllo dello schema tramite Hibernate e l'URL base del catalogo (`http://127.0.0.1:8081/shop404-product-catalog` nell'ambiente locale). URL e credenziali DB possono essere sostituiti tramite le variabili d'ambiente `SHOP404_ORDERS_DB_URL`, `SHOP404_ORDERS_DB_USER` e `SHOP404_ORDERS_DB_PASSWORD`; l'URL catalogo tramite `SHOP404_CATALOG_BASE_URL`.

### Configurazione Jakarta/Tomcat

Il catalogo legge il datasource JNDI `java:comp/env/jdbc/shop404Catalog`; username e password amministratore sono letti da `java:comp/env/adminUsername` e `java:comp/env/adminPassword`. `src/main/webapp/META-INF/context.xml.example` è un modello da copiare/configurare **fuori dal WAR**, nel contesto Tomcat locale. I valori-segnaposto devono essere sostituiti localmente; non inserire credenziali reali nei sorgenti o nella documentazione.

Il driver JDBC MySQL viene fornito da Tomcat nell'ambiente previsto. Il file di contesto effettivo e gli altri segreti locali non sono sorgenti applicativi da consegnare.

### Verifiche svolte

Nella verifica finale del progetto sono risultati verdi i test Maven dei due moduli (Spring: 18 test unitari verdi al 2026-12-27 più `contextLoads` con MySQL locale; catalogo: `7/7` verdi al 2026-12-27). Sono inoltre stati provati i flussi API del carrello, checkout e storico, il catalogo e il gateway per prodotti/categorie, operazioni amministrative CRUD, upload e caricamento diretto delle immagini, blocco checkout su prodotto disattivato e successiva riattivazione; i flussi XML pertinenti sono stati validati con i relativi XSD. I servizi sono stati verificati raggiungibili su Spring `8080` e Jakarta `8081`.

Queste prove sono state API/HTTP e statiche: **non** equivalgono a una sessione di test automatizzata con click reali su ogni browser e dispositivo.

## 3. Flussi applicativi

### 3.1 Consultazione del catalogo

1. `index.html` carica categorie e prodotti.
2. `prodotti.js` richiede le categorie a `GET /api/catalog/categories` e i prodotti casuali a `GET /api/catalog/products/random?category=...`.
3. `CatalogProxyController` inoltra la richiesta al servizio Jakarta tramite `ProductCatalogClientImpl` e `WebClient`.
4. Le Servlet Jakarta interrogano il proprio database con DAO JDBC e serializzano le risposte XML tramite JAXB.
5. Spring restituisce al browser l'XML del catalogo. Il JavaScript crea le card, filtra/ordina localmente, mostra i dettagli e permette di aggiungere un articolo.

Il dettaglio pubblico di un prodotto attivo può riportare `Esaurito` se lo stock è zero. I prodotti disattivati (`active=false`) non sono pubblici. Nella selezione casuale sono inclusi solo prodotti attivi con stock positivo.

### 3.2 Carrello e disponibilità

1. Il primo `GET /api/cart` crea, se necessario, il carrello attivo dell'utente corrente nel database Spring.
2. Per aggiungere un prodotto, il browser invia JSON a `POST /api/cart/items`; Spring ne recupera nome, prezzo e immagine dal catalogo e salva/aggiorna la riga.
3. Le righe sono persistite nel database Spring e collegate al carrello attivo.
4. Quando il carrello viene letto, Spring aggiorna gli snapshot visibili usando il dettaglio corrente del catalogo e marca ogni riga disponibile o meno. Una riga di un prodotto disattivato/non più reperibile resta nel carrello e viene evidenziata come non disponibile; l'utente può rimuoverla.
5. La quantità si modifica con `PUT`; la rimozione è manuale via `DELETE`.

Il carrello attivo è determinato lato server per l'utente corrente (oggi un id configurato senza login, `shop404.user.id`): non servono cookie né header identificativi dal client. Se il carrello è chiuso dopo un checkout, la successiva richiesta ne crea uno nuovo.

### 3.3 Checkout e ordine

1. `POST /api/checkout` rilegge dal catalogo lo stato corrente di **ogni** prodotto nel carrello.
2. Se almeno un prodotto è disattivato/inesistente o esaurito, il checkout viene rifiutato, vengono restituiti gli ID problematici e le righe rimangono nel carrello.
3. Se almeno un prezzo è cambiato rispetto all'ultimo aggiornamento del carrello, il checkout si blocca con `409` e codice `PREZZI_MODIFICATI` (totale precedente/attuale e dettaglio per prodotto): il frontend avvisa l'utente e chiede conferma; al OK ritenta con `accettaModifichePrezzo=true`, al Annulla rilegge il carrello con i prezzi aggiornati.
4. Se tutti sono disponibili (e i prezzi sono confermati se cambiati), nella transazione Spring viene creato l'ordine con una copia storica di nome, prezzo, immagine e quantità; vengono calcolati subtotali e totale.
5. Il carrello completato viene svuotato e marcato `CHECKED_OUT`; viene creato un nuovo carrello attivo.
6. La pagina di conferma usa l'ID dell'ordine per recuperare il dettaglio. Lo storico permette di rivedere le righe e aggiungere nuovamente prodotti al carrello.

Lo snapshot negli `order_items` è intenzionale: un successivo aggiornamento del catalogo non cambia il contenuto o il prezzo visualizzato per l'acquisto passato. Il catalogo non ha chiavi esterne verso il database degli ordini.

### 3.4 Amministrazione del catalogo

1. L'amministratore apre `/admin/login`; il controllo delle credenziali usa i valori JNDI.
2. Al login corretto viene invalidata un'eventuale sessione precedente e creata una nuova sessione contenente `loggedIn=true`.
3. `AdminAuthFilter` protegge `/admin/*` e reindirizza alla pagina di login se il flag non è presente.
4. La console consente creazione, modifica, disattivazione logica e riattivazione.
5. L'upload accetta immagini PNG/JPEG/GIF fino a 5 MB; il formato viene controllato sul contenuto, il file prende un nome UUID e viene salvato sotto `catalina.base/shop404-product-images`.
6. La Servlet immagini espone il file via HTTP; il browser lo richiede direttamente a Jakarta, senza passare dal gateway Spring.
7. Il logout avviene con `POST /admin/logout` e invalida la sessione.

`active` (pubblicazione/attivazione) e `stock_quantity` (disponibilità commerciale) sono distinti: disattivare non cancella la riga SQL; riattivare riporta il prodotto nelle API pubbliche. Stock zero significa esaurito, non cancellato.

## 4. API e formati

Le API di business restituiscono XML (`application/xml`), inclusi gli errori generati dai servizi Spring e Jakarta. Eccezioni di trasporto: le richieste di modifica carrello hanno corpo JSON, le immagini sono bytes con il relativo `Content-Type` e l'endpoint diagnostico `/health/db` del catalogo restituisce JSON.

### Spring Boot (porta 8080)

| Metodo e percorso | Scopo | Risposta |
|---|---|---|
| `GET /api/cart` | Crea/recupera e aggiorna il carrello attivo | XML `<carrello>` |
| `POST /api/cart/items` | Aggiunge o incrementa `{ "productId": 2, "quantity": 1 }` | XML del carrello |
| `PUT /api/cart/items/{productId}` | Imposta `{ "quantity": 3 }` (minimo 1) | XML del carrello |
| `DELETE /api/cart/items/{productId}` | Rimuove la riga | `204` |
| `POST /api/checkout` | Verifica disponibilità/prezzi e completa l'acquisto (`accettaModifichePrezzo=true` dopo la conferma) | XML ordine |
| `GET /api/orders` | Storico ordini dal più recente | XML `<ordini>` |
| `GET /api/orders/{orderId}` | Dettaglio di un ordine | XML `<ordine>` |
| `GET /api/catalog/categories` | Proxy categorie | XML |
| `GET /api/catalog/products/random?category=...&limit=...` | Proxy prodotti casuali | XML |
| `GET /api/catalog/products/{productId}` | Proxy dettaglio prodotto | XML |

Errori applicativi comuni: `400` per dati non validi o checkout bloccato; `404` per una risorsa inesistente; `405` per metodo non supportato; `415`/`406` per media type non supportato/non accettabile; `503` quando il catalogo non è raggiungibile; `500` per errori interni non previsti; `409` quando i prezzi sono cambiati e serve la conferma dell'utente (XML `<errore>` con `<codice>PREZZI_MODIFICATI</codice>`, `<totalePrecedente>`, `<totaleAttuale>` e `<variazione>` per prodotto). Le risposte XML di errore hanno forma `<errore><messaggio>...</messaggio></errore>`.

### Jakarta EE (porta 8081)

I percorsi seguenti sono relativi al context path `/shop404-product-catalog`:

| Metodo e percorso | Scopo |
|---|---|
| `GET /api/categories` | Elenco categorie XML |
| `GET /api/products/random?category=elettronica&limit=N` | Prodotti acquistabili in ordine casuale; categoria richiesta, `limit` assente o `0` significa senza limite |
| `GET /api/products.xml?categoria=elettronica` | Alias compatibile; accetta anche `category` |
| `GET /api/products/{id}` | Dettaglio di un prodotto attivo, incluso l'esaurito |
| `GET /images/{filename}` | Immagine seed del catalogo o upload admin |
| `GET /health/db` | Verifica datasource/schema e conteggio prodotti |
| `GET /admin/login` / `POST /admin/login` | Form e autenticazione amministratore |
| `GET /admin/products` | Elenco amministrativo |
| `GET /admin/products?action=new` oppure `action=edit&id=...` | Form creazione/modifica |
| `POST /admin/products` | Creazione, modifica, disattivazione o riattivazione via `action` |
| `GET /admin/logout` / `POST /admin/logout` | Conferma e terminazione sessione |

Le API pubbliche sono in sola lettura. I metodi non ammessi rispondono con `405` XML; un percorso `/api/*` sconosciuto viene gestito dal fallback XML (HEAD imposta 404 senza body). Il dettaglio pubblico esclude i disattivati ma include i prodotti attivi con stock zero.

### XML di scambio

- Entrambi i backend usano DTO XML dedicati e JAXB per la serializzazione; Spring usa JAXB anche per leggere il dettaglio/feed prodotto ricevuto dal catalogo, tramite StAX con DTD ed entità esterne disabilitate. Le entity JPA e i modelli JDBC restano indipendenti dai DTO XML.
- Catalogo: `<prodotti categoria="..."><prodotto>...` e dettaglio `<prodotto>...`; i campi principali sono `id`, `nome`, `descrizione`, `descrizioneEstesa`, `prezzo`, `marca`, `immagine`, `disponibilita`.
- Carrello: `<carrello><elemento>...` con `idProdotto`, `nome`, `prezzoUnitario`, `quantita`, `immagine`, `disponibile`. Il totale è calcolato dall'applicazione/UI a partire dalle righe.
- Ordine: `<ordine id="...">` con `data`, `stato`, `totale`, `<elementi>` e righe con identificativo/nome/prezzo/quantità/immagine/subtotale.
- Storico: `<ordini>` che contiene gli stessi elementi `<ordine>`.

JAXB si occupa dell'escaping XML dei valori testuali. `static/xml/prodotti.xsd` e `static/xml/carrello.xsd` descrivono i contratti XML lato UI; l'ordine è generato da `OrderXmlWriter`.

## 5. Persistenza e modello dati

### Database Spring: `shop404_cart_orders`

Lo schema è in `shop404-cart-orders/src/main/resources/schema.sql`; carrelli e ordini vengono creati dalle API e non richiedono dati iniziali. Per un database esistente di versioni precedenti va eseguita `shop404-cart-orders/src/main/resources/database/migration-rm-anonymous-key.sql`.

- `users`: utente logico provvisorio con `id=1`, senza email/password cliente.
- `carts`: proprietario logico (`user_id`), stato e timestamp.
- `cart_items`: prodotto identificato dall'ID remoto (nessuna FK cross-database), snapshot dei campi mostrati e quantità; una riga per prodotto per carrello.
- `orders`: utente logico, `cart_id` del carrello d'origine, stato, timestamp e totale.
- `order_items`: snapshot storico dei prodotti acquistati, prezzo, quantità, immagine e subtotale.

Le relazioni interne usano chiavi esterne; le righe del carrello/ordine vengono eliminate con il relativo padre secondo le regole definite nello schema.

### Database catalogo: `shop404_product_catalog`

Schema e categorie iniziali sono in `shop-product-catalog/src/main/resources/sql/schema.sql`; i prodotti iniziali sono in `seed.sql`.

- `categories`: nome univoco e descrizione.
- `products`: dati descrittivi e commerciali, FK verso la categoria, flag `active`, `stock_quantity`, timestamp; prezzo e stock hanno vincoli non negativi.

L'amministrazione modifica il catalogo senza creare riferimenti relazionali al DB Spring. Gli ordini storici rimangono validi anche se un prodotto viene modificato o disattivato.

## 6. Mappa file Spring Boot

### Build e documentazione

- `pom.xml`: dipendenze e build Maven/Spring Boot.
- `mvnw`, `mvnw.cmd`, `.mvn/`: Maven Wrapper, utilizzabile senza installazione globale di Maven.
- `README-backend.md`: configurazione tecnica, API e istruzioni di avvio del servizio Spring.
- `GUIDA-PROGETTO.md`: questa guida.
- `.gitignore`, `.gitattributes`: esclusioni Git e normalizzazione dei file.

### Java

- `Shop404CartOrdersApplication.java`: entry point che avvia Spring Boot.
- `config/CatalogClientConfig.java`: crea il `WebClient` per il catalogo e applica timeout di connessione/risposta.
- `controller/CartController.java`: endpoint REST del carrello, selezione del carrello attivo dell'utente corrente e risposta XML.
- `controller/CheckoutController.java`: endpoint checkout con parametro opzionale `accettaModifichePrezzo`; delega il caso d'uso e serializza l'ordine XML.
- `controller/OrderController.java`: endpoint storico e dettaglio ordine.
- `controller/CatalogProxyController.java`: endpoint proxy per categorie e prodotti.
- `dto/request/AddCartItemRequest.java`: corpo JSON per aggiungere un prodotto.
- `dto/request/UpdateCartItemRequest.java`: corpo JSON per aggiornare la quantità.
- `dto/response/CartItemResponse.java`: dati esposti di una riga carrello, incluso lo stato di disponibilità.
- `dto/response/CartResponse.java`: righe e totale calcolato.
- `dto/response/OrderItemResponse.java`: vista di una riga storica d'ordine.
- `dto/response/OrderResponse.java`: vista dell'ordine e delle sue righe.
- `entity/User.java`: utente logico a cui sono associate le entità Spring.
- `entity/Cart.java`: carrello JPA e relazione con le righe.
- `entity/CartItem.java`: prodotto del carrello; mantiene uno snapshot utile alla visualizzazione.
- `entity/Order.java`: ordine persistito con totale, stato, `cart_id` d'origine e righe.
- `entity/OrderItem.java`: snapshot storico di una riga d'ordine.
- `repository/UserRepository.java`: accesso Spring Data JPA all'utente logico.
- `repository/CartRepository.java`: ricerca e persistenza di carrelli e stato attivo.
- `repository/OrderRepository.java`: persistenza e recupero ordini ordinati per data.
- `service/CurrentUserProvider.java`: fornisce l'utente corrente (oggi id configurato senza login; in futuro autenticazione/sessione).
- `service/CartService.java`: contratto per le operazioni carrello.
- `service/CartXmlService.java`: contratto per serializzare il carrello in XML.
- `service/CheckoutService.java`: contratto del checkout con flag di accettazione delle modifiche di prezzo.
- `exception/PriceChangedException.java`: segnala il prezzo cambiato con dettaglio delle variazioni e totali precedente/attuale.
- `xml/PriceChangeErrorXml.java`: XML della risposta 409 per la conferma dei nuovi prezzi.
- `service/OrderService.java`: contratto dello storico/dettaglio.
- `service/ProductCatalogClient.java`: contratto HTTP per accedere al servizio catalogo.
- `service/impl/CartServiceImpl.java`: logica transazionale del carrello, integrazione catalogo, controllo quantità e composizione della risposta.
- `service/impl/CartXmlServiceImpl.java`: mappa le righe carrello su DTO JAXB e serializza la risposta.
- `xml/JaxbXmlCodec.java`, `xml/CartXml.java`, `xml/OrderXml.java`, `xml/OrderHistoryXml.java`: codec e DTO JAXB per le risposte; `CatalogProductXmlReader` deserializza l'XML catalogo con parser StAX protetto.
- `xml/CatalogProductReader.java`: lettura e validazione condivisa del dettaglio prodotto XML del catalogo, usata dai service carrello e checkout.
- `service/impl/CheckoutServiceImpl.java`: verifica remota di disponibilità e prezzi (blocco `409` con richiesta di conferma se cambiati), creazione ordine con snapshot e chiusura/apertura dei carrelli.
- `service/impl/OrderServiceImpl.java`: mappatura delle entità d'ordine verso DTO.
- `service/impl/ProductCatalogClientImpl.java`: chiamate `WebClient` XML a prodotti e categorie, gestione timeout ed errori HTTP.
- `exception/NotFoundException.java`: errore applicativo per risorsa assente.
- `exception/CatalogUnavailableException.java`: errore di comunicazione/risposta non valida del catalogo.
- `exception/ApiExceptionHandler.java`: traduce eccezioni in status HTTP e risposte XML uniformi.
- `xml/OrderXmlWriter.java`: serializza dettaglio e storico ordini in XML.

### Configurazione, database e UI inclusa

- `src/main/resources/application.properties`: porta, datasource, validazione schema, URL e timeout catalogo, origine CORS.
- `src/main/resources/schema.sql`: DDL e inizializzazione dell'utente logico.
- `src/main/resources/static/index.html`: pagina principale di navigazione/consultazione prodotti.
- `src/main/resources/static/carrello.html`: pagina per quantità, rimozione e checkout.
- `src/main/resources/static/conferma.html`: pagina di conferma dell'acquisto.
- `src/main/resources/static/ordini.html`: pagina dello storico e riacquisto.
- `src/main/resources/static/css/style.css`: stile condiviso delle pagine.
- `src/main/resources/static/js/prodotti.js`: categorie, caricamento XML, ricerca, filtri, ordinamento, card, dettaglio, aggiunta al carrello e contatore.
- `src/main/resources/static/js/carrello.js`: lettura/rendering XML del carrello, disponibilità, quantità, rimozione e totale.
- `src/main/resources/static/js/checkout.js`: invio checkout, avviso e conferma quando i prezzi cambiano, gestione dell'esito e navigazione alla conferma.
- `src/main/resources/static/js/conferma.js`: recupero e rendering del dettaglio dell'ordine confermato.
- `src/main/resources/static/js/ordini.js`: recupero storico, rendering e azione per riaggiungere una riga al carrello.
- `src/main/resources/static/xml/prodotti.xsd`: schema XML del catalogo atteso dalla UI.
- `src/main/resources/static/xml/carrello.xsd`: schema XML delle righe carrello.
- Le immagini prodotto seed sono incluse in `shop-product-catalog/src/main/webapp/images/`; gli upload admin sono salvati in `${catalina.base}/shop404-product-images`. Logo, favicon e icona carrello restano in `shop404-cart-orders/src/main/resources/static/immagini/`. Le immagini prodotto sono lette dalla UI tramite il proxy Spring `/images` (che inoltra a Jakarta); le grafiche UI sono servite da Spring.

### Test Spring

- `Shop404CartOrdersApplicationTests.java`: verifica il caricamento del contesto applicativo (richiede MySQL locale).
- `service/impl/CartServiceImplTest.java`: logica carrello — disponibilità catalogo, aggiornamento quantità e snapshot.
- `service/impl/CartXmlServiceImplTest.java`: test della serializzazione XML carrello.
- `service/impl/CheckoutServiceImplTest.java`: prenotazione stock, creazione ordine e compensazione in caso di errore.
- `xml/CatalogProductXmlReaderTest.java`: lettura XML dettaglio prodotto del catalogo.
- `xml/InventoryReservationXmlTest.java`: serializzazione/lettura XML delle prenotazioni stock.
- `xml/OrderXmlWriterTest.java`: test della serializzazione di ordini/storico.

## 7. Mappa file Jakarta EE

### Build e documentazione

- `pom.xml`: dipendenze, configurazione WAR e API Jakarta.
- `mvnw`, `mvnw.cmd`, `.mvn/`: Maven Wrapper.
- `README.md`: requisiti del catalogo, schema, JNDI, API, console e avvio.
- `start-local.ps1`: avvia/verifica lo stack locale e, con `-Build`, ricompila gli artefatti.
- `src/main/resources/database/mysql-admin-setup.sql`: predisposizione amministrativa MySQL per lo schema/utente del catalogo; consultare le istruzioni prima di eseguirlo.
- `.gitignore`, `.gitattributes`: esclusioni e gestione file.
- `.local/`: configurazioni/istanze locali ignorate dal controllo versione; non è codice dell'applicazione e non va condiviso con segreti.

### Java

- `config/AppConfig.java`: recupera le credenziali admin da JNDI e rifiuta configurazioni mancanti/segnaposto.
- `util/ImageStorage.java`: directory condivisa per le immagini caricate dagli admin.
- `controller/CategoriesXmlServlet.java`: espone categorie XML e helper condivisi per risposte/errori XML.
- `controller/ProductRandomXmlServlet.java`: feed casuale per categoria, alias legacy e gestione dei parametri/metodi HTTP.
- `controller/ProductDetailXmlServlet.java`: dettaglio XML di un prodotto attivo identificato dal path.
- `controller/AdminLoginServlet.java`: mostra il login e autentica l'unico amministratore configurato.
- `controller/AdminLogoutServlet.java`: mostra la conferma logout e invalida la sessione in POST.
- `controller/AdminProductsServlet.java`: operazioni console per elenco, creazione, modifica, disattivazione/riattivazione e upload immagini.
- `controller/ProductImageServlet.java`: serve via HTTP le immagini UUID presenti nella directory gestita dal servizio.
- `controller/DatabaseHealthServlet.java`: diagnostica datasource e accesso allo schema catalogo.
- `controller/ApiNotFoundServlet.java`: restituisce errori XML per endpoint `/api/*` non mappati.
- `filter/AdminAuthFilter.java`: protegge `/admin/*` controllando `loggedIn` nella sessione HTTP.
- `dao/Database.java`: lookup del datasource JNDI e apertura connessioni JDBC.
- `dao/CategoryDao.java`: lettura categorie e risoluzione ID categoria.
- `dao/ProductDao.java`: query JDBC parametrizzate per prodotti, inserimento, modifica e attivazione.
- `model/Category.java`: modello categoria.
- `model/Product.java`: modello dati prodotto, inclusi flag attivo e quantità di stock.
- `service/ProductService.java`: contratto dei casi d'uso del catalogo.
- `service/ProductXmlService.java`: contratto di generazione XML.
- `service/impl/ProductServiceImpl.java`: validazione input, normalizzazione categoria e gestione applicativa degli errori DAO.
- `service/impl/ProductXmlServiceImpl.java`: mappa prodotti/categorie su DTO JAXB e serializza le risposte XML.
- `exception/CatalogException.java`: eccezione applicativa che rappresenta errori interni/DAO del catalogo.

### Risorse web, database e viste

- `src/main/resources/sql/schema.sql`: crea database, tabelle, vincoli e categorie di base.
- `src/main/resources/sql/seed.sql`: inserisce i prodotti iniziali nelle rispettive categorie.
- `src/main/webapp/error/error.jsp`: pagina HTML generica per errori non API.
- `src/main/webapp/WEB-INF/web.xml`: riferimento al datasource JNDI, registrazione del filtro admin e mapping delle pagine errore.
- `src/main/webapp/META-INF/context.xml.example`: modello non segreto del contesto Tomcat con datasource e variabili JNDI; la configurazione reale va tenuta fuori dall'artefatto.
- `src/main/webapp/WEB-INF/views/login.jsp`: form login amministratore.
- `src/main/webapp/WEB-INF/views/products.jsp`: elenco prodotti admin e azioni per nuova voce, modifica, disattiva, riattiva e logout.
- `src/main/webapp/WEB-INF/views/product-form.jsp`: form multipart per dati prodotto, immagine, stato e stock.
- `src/main/webapp/WEB-INF/views/logout-confirm.jsp`: conferma dell'uscita dall'area amministrativa.
- `src/main/webapp/css/admin.css`: stile condiviso responsive della console; definisce griglie, tabella, badge stato/stock, form, messaggi, pulsanti e layout mobile.

Le JSP amministrative sono sotto `WEB-INF`, quindi non accessibili direttamente come file statici: vengono inoltrate dalle Servlet dopo il controllo della sessione. `login.jsp`, `products.jsp`, `product-form.jsp` e `logout-confirm.jsp` condividono `css/admin.css`; le azioni e i campi dei form mantengono le stesse Servlet e gli stessi parametri backend. Non c'è una home page custom del servizio Jakarta: la root del context non è una route applicativa e risponde 404. Per il negozio si usa la UI Spring su 8080. `error.jsp` rimanda direttamente a quella UI.

### Test catalogo

- `service/impl/ProductXmlServiceImplTest.java`: test dell'output XML generato dal catalogo.

## 8. Come seguire una richiesta nel codice

Per orientarsi nel progetto, seguire questa catena:

```text
HTTP request
  → Controller Spring / Servlet Jakarta
  → Service (regole applicative)
  → Repository JPA oppure DAO JDBC
  → Database del servizio proprietario
```

Quando è coinvolto il catalogo da Spring:

```text
Controller/Service Spring
  → ProductCatalogClient
  → ProductCatalogClientImpl
  → WebClient configurato da CatalogClientConfig
  → Servlet API Jakarta
  → ProductServiceImpl
  → ProductDao / CategoryDao
  → database catalogo
```

Le classi `controller` gestiscono HTTP e conversione richiesta/risposta; `service` contiene i casi d'uso; `repository` e `dao` isolano l'accesso alla persistenza. DTO ed entità non sono intercambiabili: i DTO definiscono ciò che viene esposto dall'API, le entità mappano il database.

## 9. Note di comportamento da ricordare

- Il carrello è associato all'utente corrente, non a un identificativo lato client; oggi è un utente logico senza login, in futuro sarà risolto via autenticazione.
- Il prezzo riletto dal catalogo viene usato nel carrello e ricontrollato prima del checkout: se è cambiato rispetto a quello visualizzato, il checkout si blocca finché l'utente non conferma i nuovi prezzi.
- Il checkout non sottrae quantità da uno stock inventariale: il catalogo espone disponibilità commerciale derivata da `active` e `stock_quantity`; qui si verifica acquistabilità e si registra l'ordine.
- Una disattivazione non cancella un prodotto dal database. Le righe già nel carrello non spariscono automaticamente.
- I dati degli ordini sono snapshot immutabili rispetto alle modifiche successive nel catalogo.
- Il catalogo e Spring possono rispondere con formati diversi solo per richieste di trasporto specifiche: il contratto pubblico dei dati è XML, le immagini sono binarie e i comandi di modifica del carrello accettano JSON.
- L'amministratore è configurato esternamente via JNDI; non esiste una password di default da usare o documentare nel codice.

## 10. Cosa contiene: dettaglio file per file

Questa sezione approfondisce il contenuto interno delle classi che implementano i flussi. I percorsi sotto `src/main/java` sono relativi al package indicato nel nome della classe.

### Spring Boot: classi e responsabilità interne

| File | Contenuto e ruolo concreto |
|---|---|
| `Shop404CartOrdersApplication.java` | `main()` invoca `SpringApplication.run`; `@SpringBootApplication` abilita configurazione automatica e scansione dei componenti dal package radice. |
| `config/CatalogClientConfig.java` | Il bean `catalogWebClient` legge URL e timeout dalle properties, configura Reactor Netty con timeout di connessione e risposta e restituisce il client condiviso. |
| `controller/CartController.java` | Mappa `GET /api/cart`, `POST /items`, `PUT /items/{productId}` e `DELETE /items/{productId}`. Delega i casi d'uso al `CartService`, che opera sul carrello attivo dell'utente corrente, e restituisce XML. |
| `controller/CheckoutController.java` | `POST /api/checkout` chiama il servizio checkout (con flag opzionale `accettaModifichePrezzo`) e serializza l'ordine in XML; il nuovo carrello attivo viene creato dal service. |
| `controller/OrderController.java` | `GET /api/orders` recupera lo storico e `GET /api/orders/{orderId}` il singolo ordine; converte i DTO in XML con `OrderXmlWriter`. |
| `controller/CatalogProxyController.java` | Espone proxy di categorie, prodotti casuali e dettaglio prodotto; le immagini vengono caricate direttamente dal browser dal servizio Jakarta. |
| `service/CartService.java`, `CheckoutService.java`, `OrderService.java`, `ProductCatalogClient.java`, `CartXmlService.java` | Interfacce dei casi d'uso e dell'integrazione esterna: definiscono i metodi che controller e implementazioni devono rispettare senza accoppiare la UI al database o al client HTTP concreto. |
| `service/impl/CartServiceImpl.java` | Trova o crea il carrello attivo, aggiunge/incrementa prodotti, aggiorna e rimuove quantità. Per il catalogo usa il client HTTP; tramite JAXB interpreta l'XML del dettaglio, aggiorna lo snapshot del prodotto e calcola disponibilità e totale. |
| `service/impl/CheckoutServiceImpl.java` | In una transazione carica il carrello, chiede al catalogo ogni prodotto, raccoglie gli ID non acquistabili e blocca senza svuotare il carrello. Se tutto è acquistabile crea `Order`/`OrderItem`, salva lo snapshot e il totale, chiude il vecchio carrello e crea quello successivo. |
| `service/impl/OrderServiceImpl.java` | Legge ordini dal repository e trasforma entità e righe nei DTO di risposta, sia per storico sia per dettaglio. |
| `service/impl/ProductCatalogClientImpl.java` | Costruisce le GET WebClient per gli endpoint XML Jakarta di prodotti e categorie, blocca in modo limitato dal timeout e traduce errori HTTP/rete in errori applicativi. |
| `service/impl/CartXmlServiceImpl.java` | Mappa ID, nome, prezzo, quantità, immagine e disponibilità in DTO JAXB per `<carrello>`. |
| `xml/OrderXmlWriter.java` | Mappa dettaglio e storico su DTO JAXB; mantiene data, stato, totale e righe snapshot con subtotale. |
| `exception/ApiExceptionHandler.java` | Centralizza la mappatura eccezioni → status HTTP/XML: non trovato, input errato, catalogo non disponibile, media type/metodo errato e errore interno. Gli errori interni sono registrati nel log e non espongono dettagli al client. |

#### Entità JPA e DTO Spring

| File | Campi/contenuto principale |
|---|---|
| `entity/User.java` | Mappa `users`: ID, email, hash password, nome visualizzato, stato attivo e data creazione. L'istanza attuale è un proprietario tecnico senza login cliente. |
| `entity/Cart.java` | Mappa `carts`: utente proprietario, stato e timestamp; contiene una relazione `OneToMany` con righe, con cascade/orphan removal. `addItem` e `removeItem` mantengono coerenti i due lati della relazione. |
| `entity/CartItem.java` | Mappa `cart_items`: FK interna al carrello, ID prodotto remoto, nome/prezzo/immagine memorizzati come snapshot e quantità. `refreshSnapshot` aggiorna i dati descrittivi correnti; l'ID del prodotto non è una FK al database catalogo. |
| `entity/Order.java` | Mappa `orders`: utente, `cart_id` d'origine, data, stato e totale; possiede le righe dell'ordine con cascade/orphan removal. |
| `entity/OrderItem.java` | Mappa `order_items`: ID prodotto remoto, nome, prezzo, immagine, quantità e subtotale calcolato. Questi valori sono una copia storica indipendente dal catalogo corrente. |
| `repository/CartRepository.java` | Estende `JpaRepository`; query `findActiveByUser` e `findActiveByUserForCheckout` (lock) caricano il carrello ACTIVE dell'utente corrente con le righe (`EntityGraph`). |
| `repository/OrderRepository.java` | Estende `JpaRepository`; recupera lo storico in ordine decrescente di data e carica le righe per storico/dettaglio con `EntityGraph`. |
| `repository/UserRepository.java` | Repository JPA standard per ottenere il record dell'utente logico. |
| `dto/request/AddCartItemRequest.java` | Record con `productId` e `quantity`, deserializzato dal JSON dell'aggiunta. |
| `dto/request/UpdateCartItemRequest.java` | Record con la nuova `quantity`. |
| `dto/response/CartItemResponse.java` | Dati di una riga presentata alla UI: ID, nome, prezzo, immagine, quantità, subtotale e disponibilità corrente. |
| `dto/response/CartResponse.java` | Lista righe e totale calcolato; non è un'entità JPA. |
| `dto/response/OrderResponse.java` | ID, data, stato, totale e lista di righe storiche. |
| `dto/response/OrderItemResponse.java` | Campi immutabili esposti per una riga dell'ordine, incluso il subtotale. |

### Jakarta EE: classi e responsabilità interne

| File | Contenuto e ruolo concreto |
|---|---|
| `config/AppConfig.java` | Fa lookup JNDI delle due credenziali admin. Se il valore manca, è vuoto o contiene il segnaposto, interrompe l'operazione invece di accettare una configurazione incompleta. |
| `controller/CategoriesXmlServlet.java` | `doGet` chiede le categorie al service e le restituisce XML UTF-8. Contiene anche gli helper usati dalle altre Servlet per risposte XML e `<errore><messaggio>...`. |
| `controller/ProductRandomXmlServlet.java` | Gestisce `/api/products/random` e `/api/products.xml`. Legge `category` o l'alias `categoria`, interpreta `limit`, normalizza la categoria e usa il service; gli altri metodi rispondono 405 XML. |
| `controller/ProductDetailXmlServlet.java` | Interpreta l'ID dal path `/api/products/{id}`, rifiuta path malformati, recupera solo prodotti attivi e restituisce 404/400/503 XML quando opportuno. |
| `controller/AdminLoginServlet.java` | `doGet` mostra il form o reindirizza un utente già autenticato; `doPost` confronta credenziali configurate con `MessageDigest.isEqual`, invalida una vecchia sessione e imposta `loggedIn=true` in una nuova. |
| `filter/AdminAuthFilter.java` | Intercetta `/admin/*`; lascia passare il login, per le altre route richiede la sessione e il flag booleano esatto `loggedIn=true`, altrimenti reindirizza. |
| `controller/AdminProductsServlet.java` | `doGet` elenca prodotti o carica il form nuovo/modifica. `doPost` interpreta l'azione, valida/costruisce il modello, gestisce create/update/deactivate/activate e mostra gli errori nel form. I metodi privati validano ID e input, salvano upload raster UUID e rimuovono file appena caricati se il salvataggio fallisce. |
| `controller/ProductImageServlet.java` | Accetta solo nomi UUID con estensione permessa, normalizza il percorso e verifica che il file stia nella directory immagini e sia regolare; restituisce bytes, MIME coerente e header `nosniff`. |
| `controller/ApiNotFoundServlet.java` | Fallback `/api/*` che mantiene la risposta XML anche quando l'endpoint non esiste; i metodi HTTP espliciti restituiscono 404 XML. |
| `controller/DatabaseHealthServlet.java` | Esegue una query breve sul datasource per controllare database e numero prodotti; restituisce JSON UP/DOWN solo per diagnostica, non è un endpoint di catalogo. |
| `dao/Database.java` | Risolve `jdbc/shop404Catalog` attraverso `InitialContext` e apre una connessione dal pool Tomcat. |
| `dao/CategoryDao.java` | Legge categorie ordinate per nome e cerca l'ID categoria usando connessione/statement parametrizzati. |
| `dao/ProductDao.java` | Contiene le query SQL: prodotti casuali acquistabili, dettaglio pubblico attivo, elenco/dettaglio admin, insert/update, disattivazione e riattivazione. Mappa le colonne nel modello e lega i parametri con `PreparedStatement`. |
| `service/ProductService.java` e `ProductXmlService.java` | Contratti per consultazione/modifica del catalogo e serializzazione XML. |
| `service/impl/ProductServiceImpl.java` | Verifica limiti, ID, nome, prezzo, stock e categoria; normalizza la categoria per la ricerca casuale; traduce SQL exception in `CatalogException`. |
| `service/impl/ProductXmlServiceImpl.java` | Mappa feed, dettaglio e categorie su DTO JAXB e converte stock/attivazione in `Disponibile` o `Esaurito`. |
| `model/Product.java` | Oggetto Java semplice con ID, descrizioni, prezzo, brand, immagine, categoria, stato, quantità stock e timestamp. |
| `model/Category.java` | Oggetto Java semplice con ID, nome e descrizione categoria. |
| `exception/CatalogException.java` | Runtime exception usata dal service per riportare errori DB/operazioni al controller senza esporre JDBC alla Servlet. |
| `controller/AdminLogoutServlet.java` | `GET` mostra conferma; `POST` invalida la sessione e torna alla pagina login. |

### File database, interfaccia e amministrazione: contenuti precisi

- **Spring `schema.sql`** definisce cinque tabelle. `users` è il proprietario logico; `carts` lega l'utente e stato; `cart_items` usa vincolo unico `(cart_id, product_id)` e check su prezzo/quantità; `orders` registra totale, stato, `cart_id` d'origine e data; `order_items` conserva lo snapshot e il `line_total`. FK e `ON DELETE CASCADE` sono solo interne a questo schema.
- **Catalogo `schema.sql`** crea `categories` e `products`; la FK `category_id`, unicità nome prodotto per categoria, check prezzo/stock e timestamp proteggono la coerenza dei dati.
- **Catalogo `seed.sql`** aggiunge i prodotti demo nelle categorie iniziali, con campi descrittivi, prezzo, brand, percorso immagine e stock. Il servizio Jakarta converte i riferimenti seed `immagini/...` nell'URL relativo `/images/...`; il frontend lo completa con la base URL Jakarta.
- **`WEB-INF/web.xml`** dichiara il riferimento al datasource JNDI, associa `AdminAuthFilter` a `/admin/*` e inoltra errori HTTP selezionati a `error.jsp`.
- **`context.xml.example`** mostra i nomi delle risorse JNDI e i segnaposto di configurazione; non deve contenere password effettive né essere usato al posto della configurazione esterna locale.
- **`index.html`** (Spring) contiene header, navigazione carrello/ordini, selettore categorie, ricerca, ordinamento, griglia prodotti, stato accessibile, footer e dialog dettaglio. Include jQuery e `prodotti.js`.
- **`carrello.html`** fornisce i contenitori DOM per righe e totale e il pulsante checkout; carica gli script necessari al contatore, al carrello e al checkout.
- **`conferma.html`** espone il contenitore stato/conferma e i link di ritorno; `conferma.js` legge l'ID ordine dalla pagina e interroga l'API dettaglio.
- **`ordini.html`** fornisce i contenitori per stato e lista storico; `ordini.js` li popola e crea i pulsanti di riacquisto.
- **`style.css`** definisce presentazione condivisa, layout responsive, card, form, modale, carrello e stati/interazioni.
- I documenti HTML caricano jQuery 3.7.1 da `code.jquery.com`; se la rete/CDN non è raggiungibile, gli script UI che dipendono da jQuery non possono avviarsi anche se le API backend restano disponibili.
- **Le immagini prodotto `.jpg`** sono incluse nel WAR Jakarta; logo, favicon e icona carrello `.svg` sono asset UI serviti da Spring.
- **`prodotti.xsd` e `carrello.xsd`** sono gli schemi per verificare struttura e tipi degli XML attesi dal browser.
- **`login.jsp`** raccoglie username/password e mostra messaggi; **`products.jsp`** rende tabella admin e azioni POST; **`product-form.jsp`** invia `multipart/form-data` con campi descrittivi, categoria, prezzo, stato, stock e file immagine; **`logout-confirm.jsp`** chiede conferma prima del POST.
- **`error.jsp`** è una pagina HTML generica e non viene usata dalle API, che hanno il fallback XML; il suo link torna alla UI Spring sulla porta 8080.

### File di supporto e di build

- I due `pom.xml` sono le definizioni riproducibili di dipendenze, versione Java e packaging. Il POM Spring produce il JAR eseguibile; quello catalogo produce il WAR con API Servlet/MySQL in scope `provided`.
- `mvnw` (Unix) e `mvnw.cmd` (Windows) scaricano/usano Maven senza chiedere una versione globale. `shop404-cart-orders/.mvn/wrapper/maven-wrapper.properties` indica Maven `3.10.2`; `shop-product-catalog/.mvn/wrapper/maven-wrapper.properties` indica Maven `3.9.16` e wrapper `3.3.4`.
- I due `src/main/resources/database/mysql-admin-setup.sql` sono script da amministratore: creano schema e utente SQL applicativo dedicato con privilegi necessari. Il segnaposto password va sostituito localmente prima dell'esecuzione; non sono script da eseguire con un account applicativo.
- `start-local.ps1` è un orchestratore locale Windows: verifica Java e configurazioni, opzionalmente compila i due progetti, avvia MySQL locale se necessario, crea utenti/schema e importa DDL/seed, installa il context JNDI in Tomcat, avvia WAR e JAR e fa richieste HTTP di smoke test a health DB, categorie, proxy catalogo e UI.
- `.gitignore` esclude output e file locali; `.gitattributes` uniforma attributi/terminatori di riga.
- `README-backend.md` e `README.md` descrivono rispettivamente servizio Spring e servizio Jakarta: configurazione, API, avvio e dipendenze. Sono guide operative complementari, non file caricati dall'applicazione.
- I `.gitignore` chiariscono quali file non si versionano: Spring esclude artefatti/IDE e anche `src/main/resources/application.properties` (file presente localmente ma ignorato); il catalogo esclude `.local/` e il context Tomcat privato `src/main/webapp/META-INF/context.xml`. I file runtime ignorati possono essere necessari sulla macchina per avviare lo stack, ma non sono un sostituto della configurazione documentata.

## 11. Strumenti e dipendenze

| Strumento/tecnologia | Dove e perché |
|---|---|
| Java 17 | Target di compilazione (`release 17`) dichiarato nei POM; il JDK installato può essere più recente. Usato per servizi, DAO, Servlet e modelli. |
| Spring Boot 4.0.0 | Applicazione carrello/ordini: avvio, configurazione, dependency injection, MVC e gestione errori. |
| Spring MVC / Servlet API | Controller REST Spring e Servlet Jakarta; gestiscono metodi, path, cookie, sessione e risposte. |
| Spring Data JPA / Hibernate | Mapping delle entità Spring, repository, relazioni e transazioni del carrello/ordine; all'avvio Hibernate verifica lo schema senza rigenerarlo (`ddl-auto=validate`). |
| WebClient + Spring WebFlux/Reactor Netty | Client HTTP reattivo utilizzato da Spring per parlare con Jakarta. In questo progetto i metodi di servizio attendono la risposta con `.block(Duration)` e timeout: l'applicazione Spring non diventa per questo un server WebFlux. |
| JDBC + `PreparedStatement` | Accesso esplicito al DB del catalogo tramite DAO, query parametrizzate e risorse chiuse con try-with-resources. |
| MySQL 8 / MySQL Connector/J | Persistenza relazionale separata per i due servizi. Connector/J è runtime in Spring e fornito dal container nel WAR Jakarta previsto. |
| Apache Tomcat 11.0.29 locale | Container del WAR Jakarta; fornisce Servlet 6.1/JNDI e il pool datasource configurato. |
| Jakarta Servlet 6.1, JSP e JSTL 3 | API web e viste server-side per la console amministrativa del catalogo. Le pagine pubbliche del negozio sono invece statiche in Spring. |
| Jakarta XML Binding (JAXB) | Serializza DTO XML per catalogo, carrello, ordini ed errori e deserializza le risposte prodotto nel servizio Spring. |
| StAX (`XMLInputFactory`) | Fornisce a JAXB un parser streaming con DTD ed entità esterne disabilitate per l'XML ricevuto dal catalogo. |
| XML e XSD | Formato dati per feed prodotti, carrello e ordini; gli XSD descrivono i contratti catalogo/carrello. |
| Java `ImageIO` | Verifica che il contenuto upload sia un'immagine reale e rileva il formato; non si fida del solo nome/estensione inviati dal browser. |
| HTML5, CSS, JavaScript e jQuery 3.7.1 | UI statica servita da Spring. Le pagine includono jQuery da CDN; gli script applicativi parsano XML e aggiornano DOM/interazioni. |
| Maven e Maven Wrapper | Build, gestione dipendenze, test, packaging; consente di ripetere i comandi Maven su Windows con `mvnw.cmd`. |
| JUnit 6.1.3 (catalogo) e test Spring Boot | Test unitari XML e test di caricamento contesto nei due progetti. |
| PowerShell (`start-local.ps1`) | Avvio integrato dello stack su Windows, provisioning DB e controlli smoke HTTP. |

### Dipendenze dichiarate nei POM

- **Spring `pom.xml`:** `spring-boot-starter-data-jpa` per JPA/repository/transazioni; `spring-boot-starter-webmvc` per server e controller; `spring-boot-starter-webflux` per `WebClient`; `mysql-connector-j` a runtime; starter test JPA e Web MVC in scope test. Versioni Spring sono gestite dal parent Boot `4.0.0`; compilazione `release 17`.
- **Catalogo `pom.xml`:** `jakarta.servlet-api 6.1.0` e `mysql-connector-j 9.5.0` in scope `provided`; JSTL API 3.0.2 e implementazione 3.0.1 per JSP; JUnit Jupiter 6.1.3 per i test; Maven Compiler Plugin 3.13.0 e WAR Plugin 3.5.1. Packaging `war`, compilazione `release 17`.
- La versione Maven usata non è uguale nei due wrapper: Spring scarica Maven 3.10.2, catalogo Maven 3.9.16. Per le normali build usare il wrapper di ciascun modulo, non assumere che Maven globale o un wrapper dell'altro progetto siano identici.

### Cosa verificano i test presenti

| File test | Cosa esercita |
|---|---|
| `Shop404CartOrdersApplicationTests.java` | Avvia il contesto Spring con `@SpringBootTest`; il metodo `contextLoads` fallisce se l'applicazione non riesce a configurarsi. Nell'ambiente locale la configurazione DB deve essere disponibile. |
| `CartXmlServiceImplTest.java` | Verifica round-trip JAXB per carrello vuoto e con righe, inclusi caratteri speciali e disponibilità true/false. |
| `OrderXmlWriterTest.java` | Verifica round-trip JAXB, ID, data, valori testuali, quantità/subtotale e storico con più ordini. |
| `CatalogProductXmlReaderTest.java` | Verifica la lettura JAXB di prodotto singolo/feed e il rifiuto di documenti con DOCTYPE. |
| `ProductXmlServiceImplTest.java` | Verifica feed prodotti, dettaglio, categorie, valori serializzati e derivazione delle etichette `Disponibile`/`Esaurito`. |

I test unitari XML non avviano MySQL. Il test di contesto Spring coinvolge invece l'avvio completo dell'applicazione e quindi richiede la configurazione di runtime prevista. I test di integrazione end-to-end descritti nella sezione 2 sono stati eseguiti separatamente dagli unit test.

## 12. File locali e artefatti generati

La guida inventaria i file applicativi mantenuti sotto i due progetti, non ogni file creato dagli strumenti in esecuzione. In particolare:

- `target/` contiene classi compilate, JAR/WAR, report e output Maven; si rigenera con la build.
- `.local/` del catalogo contiene Tomcat/MySQL locali, context effettivo, log e configurazioni di sviluppo; non è parte del WAR e non va condiviso se contiene credenziali.
- `.verification/` può contenere log locali della verifica/avvio, non logica necessaria all'applicazione.
- `.idea/` contiene impostazioni dell'IDE, non necessarie per compilare o avviare i servizi.
- `mvnw` può scaricare la distribuzione Maven prevista dal wrapper nella cache utente; tale cache non è una dipendenza da includere nel progetto.

Perciò, quando si parla di “ogni file”, i file con comportamento del progetto sono quelli elencati nelle mappe delle sezioni 6 e 7, inclusi test, configurazione, SQL, viste, script e asset. Cache, log e output generato sono invece spiegati qui come artefatti ambientali, non come sorgenti da studiare o consegnare.

## 13. Glossario rapido per presentare il progetto

- **Controller / Servlet:** punto d'ingresso HTTP. Legge path, parametri, cookie o sessione; restituisce status, header e corpo. Non dovrebbe contenere query SQL o tutta la logica di business.
- **Service:** implementa il caso d'uso. Per esempio `CheckoutServiceImpl` orchestra verifica remota, transazione Spring, salvataggio ordine e chiusura del carrello.
- **Repository JPA:** interfaccia Spring che lavora sulle entità del database ordini/carrelli e genera query standard o dichiarate con JPQL.
- **DAO JDBC:** strato esplicito del catalogo. Apre la connessione JNDI e usa SQL parametrizzato per leggere/scrivere prodotti e categorie.
- **Entity:** oggetto Java mappato su una tabella (es. `Cart` → `carts`). Le relazioni JPA modellano solo il database Spring.
- **DTO:** oggetto di trasporto API (es. `CartResponse`); definisce i dati restituiti e non è una tabella.
- **Snapshot:** copia dei dati del prodotto registrata nella riga carrello/ordine. Lo snapshot dell'ordine conserva il prezzo/nome comprati anche se il catalogo cambia.
- **WebClient:** client HTTP Spring usato per chiamare il catalogo; permette ai due processi di restare indipendenti e impedisce l'accesso diretto al DB remoto.
- **JNDI / DataSource:** meccanismo con cui Tomcat fornisce al catalogo il pool di connessioni e i valori di configurazione senza inserirli nel codice.
- **Soft delete / disattivazione logica:** il record resta nel DB e `active=false` lo nasconde al pubblico. È distinto da stock zero, che significa soltanto “esaurito”.
- **Carrello per utente:** il carrello attivo è associato all'utente corrente nel DB; non esiste un cookie anonimo né un identificativo nel browser.
- **XML / XSD:** XML è la rappresentazione dei dati scambiati; XSD definisce la forma ammessa per alcune risposte e aiuta a rilevare incompatibilità tra backend e UI.
- **Transazione:** unità atomica del checkout: o vengono salvati ordine/righe e aggiornato il carrello, o il DB Spring effettua rollback. La chiamata HTTP al catalogo è un servizio separato e non condivide una transazione DB.
- **WAR / JAR:** il catalogo è un WAR caricato da Tomcat; Spring è un JAR avviabile autonomamente.

