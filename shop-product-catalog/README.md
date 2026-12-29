# Shop404 Product Catalog (Jakarta Servlet/JSP)

Servizio WAR per Tomcat 11 (Jakarta Servlet 6.1, JSP/JSTL, JDBC) che espone il catalogo prodotti tramite API XML e offre una console di amministrazione. Usa un database MySQL dedicato (`shop404_product_catalog`), separato da quello di `shop404-cart-orders`; gli altri servizi ottengono i dati solo via HTTP.

## Architettura

- `controller`: servlet per API XML (`/api/categories`, `/api/products/random`, `/api/products.xml`, `/api/products/{id}`, `/api/*` fallback), immagini (`/images/*`), health check (`/health/db`) e console admin (`/admin/login`, `/admin/logout`, `/admin/products`).
- `service` / `service.impl`: logica applicativa e serializzazione XML con JAXB; `xml`: DTO XML dedicati e codec JAXB, separati dai modelli e dal DAO; `dao`: accesso JDBC al datasource JNDI; `model`: Product, Category.
- `filter.AdminAuthFilter`: protegge `/admin/*` verificando il flag `loggedIn` in sessione; `/admin/login` è escluso.
- `config.AppConfig`: legge username e password admin da JNDI (`java:comp/env/adminUsername`, `java:comp/env/adminPassword`).
- `util.ImageStorage`: directory condivisa per le immagini caricate dagli admin.
- `controller.InventoryReservationServlet`: accetta dal servizio ordini prenotazioni XML firmate con il token interno condiviso.
- `webapp/WEB-INF/views`: JSP della console admin (MVC); `webapp/css/admin.css`: stile responsive condiviso per login e gestione; `error/error.jsp`: pagina di errore per le route non-API.

## Database e configurazione

1. Eseguire `src/main/resources/database/mysql-admin-setup.sql` come amministratore MySQL, dopo aver sostituito la password segnaposto: crea database e utente applicativo dedicato.
2. Eseguire `src/main/resources/sql/schema.sql` e `src/main/resources/sql/seed.sql` (entrambi rieseguibili: `CREATE TABLE IF NOT EXISTS`, `INSERT IGNORE`; il seed è UTF-8).
3. Copiare `src/main/webapp/META-INF/context.xml.example` in `$CATALINA_BASE/conf/Catalina/localhost/shop404-product-catalog.xml` e inserire credenziali reali di datasource e amministratore. Il file con i segreti resta fuori dal WAR e non va versionato. Esempio di URL JDBC: `jdbc:mysql://localhost:3306/shop404_product_catalog?connectionTimeZone=Europe/Rome&characterEncoding=UTF-8`.

Il WAR non contiene `META-INF/context.xml`: il datasource `jdbc/shop404Catalog` e le credenziali admin sono forniti dal context XML esterno di Tomcat. Il driver MySQL Connector/J non è incluso nel WAR (`provided`): il Tomcat 11 del corso lo fornisce già in `lib`.

## API XML

Tutte le risposte delle API sono `application/xml; charset=UTF-8`. Gli errori hanno formato uniforme `<?xml version="1.0" encoding="UTF-8"?><errore><messaggio>...</messaggio></errore>`.

- `GET /api/categories`: categorie disponibili.
- `GET /api/products/random?category=elettronica[&limit=N]`: prodotti attivi con stock positivo della categoria, in ordine casuale. `category` è obbligatoria e non sensibile al maiuscolo; `limit` è facoltativo (assente o `0` = tutti i prodotti acquistabili). `400` per categoria/limite non validi, `503` per database non disponibile.
- `GET /api/products.xml?categoria=elettronica`: alias compatibile con il client del primo rilascio (accetta anche `category` e `limit`).
- `GET /api/products/{id}`: dettaglio di un prodotto attivo. I prodotti attivi con stock zero sono restituiti con `<disponibilita>Esaurito</disponibilita>`; i prodotti disattivati o inesistenti restituiscono `404`, gli id non numerici `400`.
- `POST /api/inventory/reservations`: API interna del checkout (`application/xml`) con header `X-Shop404-Internal-Token` e body `<prenotazione><elemento><idProdotto>12</idProdotto><quantita>2</quantita></elemento></prenotazione>`. Scala in un'unica transazione tutte le quantità solo se ogni prodotto è attivo e ha stock sufficiente; altrimenti annulla tutte le modifiche e risponde `409`. Richiede `SHOP404_CATALOG_INTERNAL_TOKEN`; senza token configurato non esegue aggiornamenti (`503`).
- `GET /health/db`: stato del datasource e numero prodotti.
- `GET /images/{filename}`: immagini seed/UI incluse in `src/main/webapp/images/` e immagini caricate dagli admin; i file assenti o i nomi non validi restituiscono `404` XML.
- Metodi non previsti sulle API restituiscono `405` XML; percorsi `/api/...` sconosciuti restituiscono `404` XML.

Le risposte prodotto mantengono i nomi XML del frontend: `id`, `nome`, `descrizione`, `descrizioneEstesa`, `prezzo`, `marca`, `immagine`, `disponibilita`. Il campo immagine contiene il percorso Jakarta `/images/{filename}`.

Feed, dettaglio, categorie ed errori sono serializzati con JAXB a partire da DTO XML dedicati; gli oggetti `Product`/`Category` e l'accesso JDBC non sono accoppiati alle annotazioni XML.

## Amministrazione

Aprire `/admin/login`. Le credenziali sono quelle configurate nel context XML. Dopo il login (flag `loggedIn` in sessione) la console `/admin/products` consente di creare, modificare, disattivare logicamente e riattivare prodotti. La disattivazione imposta `active=false`: il prodotto scompare dalle API pubbliche e non è più acquistabile, ma resta nel database.

Le immagini iniziali del catalogo sono incluse nel WAR in `src/main/webapp/images/`. Il form prodotto accetta immagini PNG, JPEG o GIF fino a 5 MB. Il formato viene verificato leggendo il contenuto con `ImageIO` e l'estensione deriva dal formato rilevato; gli upload sono salvati con nome UUID in `${catalina.base}/shop404-product-images` e serviti da `/images/{nome}`. Il riferimento salvato nel prodotto è `/images/{nome}`; di default la UI Spring lo risolve tramite il proprio proxy `/images` (che inoltra a Jakarta); impostando il meta `catalog-image-base-url` la UI carica il file direttamente da Jakarta. In caso di errore di validazione/salvataggio il file caricato viene rimosso; in caso di sostituzione viene eliminata l'immagine precedente se caricata. Il logout è via `POST /admin/logout` e invalida la sessione.

## Build, test e avvio locale

- Build e test: `.\mvnw.cmd clean package` (JUnit 5, 7 test in 3 classi). Produce `target/shop404-product-catalog.war`.
- Deploy: copiare il WAR in Tomcat 11 come `shop404-product-catalog.war` con il context XML esterno indicato sopra.
- Avvio locale completo: dalla cartella `shop404-product-catalog` eseguire `.\start-local.ps1` (aggiungere `-Build` per ricompilare entrambi i progetti). Lo script usa MySQL locale sulla porta 3307 con i due schemi separati, applica schema e seed UTF-8, copia `.local/context.xml` in Tomcat, avvia MySQL/Tomcat/Spring (se non già attivi) e verifica DB, API e proxy. Al primo avvio genera il token interno in `.local/local-secrets.properties` (ignorato da Git) e lo passa a entrambi i servizi. Richiede `.local/context.xml`, le credenziali root MySQL e gli artefatti compilati.

Con lo stack locale attivo: UI Shop404 e API Spring su `http://127.0.0.1:8080/`; API catalogo e admin sono sotto `http://127.0.0.1:8081/shop404-product-catalog/` (per esempio `/api/categories` e `/admin/login`). Non c'è una pagina home pubblica custom alla radice del servizio Jakarta: la root del context non è una route applicativa e risponde 404.
