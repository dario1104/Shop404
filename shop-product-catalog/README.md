# Shop404 Product Catalog (Jakarta Servlet/JSP)

Servizio WAR per Tomcat 11 (Jakarta Servlet 6.1, JSP/JSTL, JDBC) che espone il catalogo prodotti tramite API XML e offre una console di amministrazione. Usa un database MySQL dedicato (`shop404_product_catalog`), separato da quello di `shop404-cart-orders`; gli altri servizi ottengono i dati solo via HTTP.

## Architettura

- `controller`: servlet per API XML (`/api/categories`, `/api/products/random`, `/api/products/{id}`, `/api/*` fallback), immagini (`/images/*`) e console admin (`/admin/login`, `/admin/logout`, `/admin/products`).
- `service` / `service.impl`: logica applicativa e serializzazione XML con JAXB; `xml`: DTO XML dedicati e codec JAXB, separati dai modelli e dal DAO; `dao`: accesso JDBC al datasource JNDI; `model`: Product, Category.
- `filter.AdminAuthFilter`: protegge `/admin/*` verificando il flag `loggedIn` in sessione; `/admin/login` è escluso.
- `controller.AdminLoginServlet`: legge username e password admin da JNDI (`java:comp/env/adminUsername`, `java:comp/env/adminPassword`).
- `controller.InventoryReservationServlet`: accetta dal servizio ordini prenotazioni XML per il checkout.
- `webapp/WEB-INF/views`: JSP della console admin (MVC); `webapp/css/admin.css`: stile responsive condiviso per login e gestione; `error/error.jsp`: pagina di errore per le route non-API.

## Database e configurazione

1. Creare database e utente applicativo MySQL dedicato come amministratore.
2. Eseguire `src/main/resources/sql/schema.sql` e `src/main/resources/sql/seed.sql` (entrambi rieseguibili: `CREATE TABLE IF NOT EXISTS`, `INSERT IGNORE`; il seed è UTF-8).
3. Copiare `src/main/webapp/META-INF/context.xml.example` in `$CATALINA_BASE/conf/Catalina/localhost/shop404-product-catalog.xml` e inserire credenziali reali di datasource e amministratore. Il file con i segreti resta fuori dal WAR e non va versionato. Esempio di URL JDBC: `jdbc:mysql://localhost:3306/shop404_product_catalog?connectionTimeZone=Europe/Rome&characterEncoding=UTF-8`.

Il WAR non contiene `META-INF/context.xml`: il datasource `jdbc/shop404Catalog` e le credenziali admin sono forniti dal context XML esterno di Tomcat. Il driver MySQL Connector/J non è incluso nel WAR (`provided`): il Tomcat 11 del corso lo fornisce già in `lib`.

## API XML

Tutte le risposte delle API sono `application/xml; charset=UTF-8`. Gli errori hanno formato uniforme `<?xml version="1.0" encoding="UTF-8"?><errore><messaggio>...</messaggio></errore>`.

- `GET /api/categories`: categorie disponibili.
- `GET /api/products/random?categoria=elettronica`: restituisce in ordine casuale tutti i prodotti attivi della categoria, inclusi quelli con stock zero come Esaurito. Il seed iniziale contiene 5 prodotti per categoria: 5 è il minimo previsto all'avvio, non un massimo del feed. Admin può disattivare o cambiare la categoria dei prodotti senza vincoli sul numero di record, quindi il feed può contenere anche meno di 5 elementi. `categoria` è obbligatoria e non sensibile al maiuscolo. `400` per categoria non valida, `503` per database non disponibile.
- `GET /api/products/{id}`: dettaglio di un prodotto attivo. I prodotti attivi con stock zero sono restituiti con `<disponibilita>Esaurito</disponibilita>`; i prodotti disattivati o inesistenti restituiscono `404`, gli id non numerici `400`.
- `POST /api/inventory/reservations`: API interna del checkout (`application/xml`) con body `<prenotazione><elemento><idProdotto>12</idProdotto><quantita>2</quantita></elemento></prenotazione>`. Scala in un'unica transazione tutte le quantità solo se ogni prodotto è attivo e ha stock sufficiente; altrimenti annulla tutte le modifiche e risponde `409`.
- `GET /images/{filename}`: immagini seed/UI incluse in `src/main/webapp/images/` e immagini caricate dagli admin; i file assenti o i nomi non validi restituiscono `404` XML.
- Metodi non previsti sulle API restituiscono `405` XML; percorsi `/api/...` sconosciuti restituiscono `404` XML.

Le risposte prodotto mantengono i nomi XML del frontend: `id`, `nome`, `descrizione`, `descrizioneEstesa`, `prezzo`, `marca`, `immagine`, `disponibilita`. Il campo immagine contiene il percorso Jakarta `/images/{filename}`.

Feed, dettaglio, categorie ed errori sono serializzati con JAXB a partire da DTO XML dedicati; gli oggetti `Product`/`Category` e l'accesso JDBC non sono accoppiati alle annotazioni XML.

## Amministrazione

Aprire `/admin/login`. Le credenziali sono quelle configurate nel context XML. Dopo il login (flag `loggedIn` in sessione) la console `/admin/products` consente di creare, modificare, disattivare logicamente e riattivare prodotti. La disattivazione imposta `active=false`: il prodotto scompare dalle API pubbliche e non è più acquistabile, ma resta nel database.

Le immagini iniziali del catalogo sono incluse nel WAR in `src/main/webapp/images/`. Il form prodotto accetta immagini PNG, JPEG o GIF fino a 5 MB. Il formato viene verificato leggendo il contenuto con `ImageIO` e l'estensione deriva dal formato rilevato; gli upload sono salvati con nome UUID in `${catalina.base}/shop404-product-images` e serviti da `/images/{nome}`. Il riferimento salvato nel prodotto è `/images/{nome}`; di default la UI Spring lo risolve tramite il proprio proxy `/images` (che inoltra a Jakarta); impostando il meta `catalog-image-base-url` la UI carica il file direttamente da Jakarta. In caso di errore di validazione/salvataggio il file caricato viene rimosso; in caso di sostituzione viene eliminata l'immagine precedente se caricata. Il logout è via `GET /admin/logout` e invalida la sessione.

## Build, test e avvio locale

- Build e test: `.\mvnw.cmd clean package` (JUnit 5, 14 test in 5 classi). Produce `target/shop404-product-catalog.war`.
- Deploy: copiare il WAR in Tomcat 11 come `shop404-product-catalog.war` con il context XML esterno indicato sopra.
- Avvio locale: avvia MySQL e crea database/utenti; applica `src/main/resources/sql/schema.sql` e `src/main/resources/sql/seed.sql`; avvia Tomcat con il WAR (credenziali JNDI in `src/main/webapp/META-INF/context.xml`) e Spring Boot dalla cartella `shop404-cart-orders` (main class `Shop404CartOrdersApplication`), ad esempio dalle run configuration di IntelliJ.

Con lo stack locale attivo: UI Shop404 e API Spring su `http://127.0.0.1:8080/`; API catalogo e admin sono sotto `http://127.0.0.1:8081/shop404-product-catalog/` (per esempio `/api/categories` e `/admin/login`). La radice del context Jakarta reindirizza a `/admin/login`, senza rimandare alla UI pubblica.
