# Test dell'applicazione Shop404

Documento di riferimento per **tutti i test** del progetto: test automatici e prove manuali, backend e frontend.

## Moduli e indirizzi

| Modulo | Tecnologia | Base URL | Ruolo |
|---|---|---|---|
| `shop404-cart-orders` | Spring Boot (Java 17) | `http://localhost:8080` | UI pubblica, carrello, checkout, storico ordini, proxy catalogo/immagini |
| `shop-product-catalog` | Jakarta EE / Tomcat 11 | `http://localhost:8081/shop404-product-catalog` | Catalogo XML, magazzino, admin CRUD prodotti |
| MySQL | database | `127.0.0.1` (porta configurata nei due moduli; lo stack locale usa `start-local.ps1`) | Due schema: `shop404_product_catalog`, `shop404_cart_orders` |

Pagine frontend servite da Spring (`http://localhost:8080`):

- `index.html` — catalogo pubblico
- `carrello.html` — carrello e checkout
- `conferma.html?id=<orderId>` — conferma ordine
- `ordini.html` — storico ordini

Pagine admin Jakarta (Tomcat):

- `/shop404-product-catalog/admin/login` — login admin
- `/shop404-product-catalog/admin/products` — elenco/gestione prodotti
- `/shop404-product-catalog/admin/logout` — logout

> Nota multiutente: oggi esiste un solo utente logico (`shop404.user.id=1`, senza login). Carrelli e ordini sono già associati a `user_id`; i test multiutente veri e propri saranno possibili solo dopo l'introduzione dell'autenticazione.

## 0. Prerequisiti

1. MySQL attivo con i due schema creati (vedi sezione 5 per il reset).
2. Token interno configurato **uguale su entrambi i servizi** come variabile d'ambiente `SHOP404_CATALOG_INTERNAL_TOKEN` (nello stack locale i valori sono generati e conservati in `.local/local-secrets.properties`).
3. Credenziali admin Jakarta configurate in `META-INF/context.xml` / `AppConfig` (username/password admin: non reportate qui per sicurezza).
4. Avvio completo dello stack locale (consigliato):

```powershell
cd shop-product-catalog
.\start-local.ps1          # avvia MySQL, Tomcat Catalogo (:8081) e Spring (:8080)
```

In alternativa, i due moduli si avviano separatamente (`.\mvnw.cmd spring-boot:run` per Spring; deploy del WAR Jakarta su Tomcat).

Verifica rapida che tutto risponda:

```bash
curl -s http://localhost:8081/shop404-product-catalog/health/db
# atteso: {"status":"UP","database":"shop404_product_catalog","products":25}
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/index.html
# atteso: 200
```

---

## 1. Test automatici e prove manuali equivalenti

Per **ogni test automatico** è indicata la **prova manuale equivalente** da fare direttamente sull'app, provando le funzionalità in persona. Quando un comportamento non è riproducibile dall'interfaccia, è indicato il controllo manuale alternativo via API.

### 1.1 Backend Spring — `shop404-cart-orders`

Comandi:

```bash
cd shop404-cart-orders
.\mvnw.cmd test            # Windows
sh mvnw test               # Git Bash
```

Esecuzione di un sottoinsieme:

```bash
sh mvnw test -Dtest='CheckoutServiceImplTest,PriceChangeErrorXmlTest'
```

Risultato atteso al 2026-12-27: **19 test, 0 fallimenti** (18 unitari + `contextLoads` che richiede MySQL locale).

#### `CartServiceImplTest` (4 test)

1. **`doesNotAddProductWhenCatalogReportsItUnavailable`** — non aggiunge al carrello un prodotto non disponibile.
   *Prova manuale:* da admin Jakarta **disattiva** un prodotto; dal catalogo pubblico (`index.html`) prova ad aggiungerlo → messaggio di errore e il prodotto non entra nel carrello.
2. **`doesNotAddProductMissingFromCatalog`** — non aggiunge un prodotto inesistente nel catalogo.
   *Prova manuale:* non riproducibile dalla UI (un prodotto inesistente non è visualizzato). Controllo via API: `POST /api/cart/items` con `{"productId":99999,"quantity":1}` → atteso `404`.
3. **`doesNotUpdateQuantityWhenCatalogReportsItUnavailable`** — non aggiorna la quantità se il prodotto non è disponibile.
   *Prova manuale:* aggiungi un prodotto, disattivalo da admin, apri `carrello.html` e prova a modificare la quantità → la modifica viene respinta con errore e la quantità resta invariata.
4. **`updatesQuantityAndRefreshesSnapshotFromCatalog`** — aggiorna quantità e snapshot da catalogo.
   *Prova manuale:* in `carrello.html` modifica la quantità → subtotali e totale aggiornati; poi cambia il prezzo da admin Jakarta e ricarica `carrello.html` → il nuovo prezzo è mostrato.

#### `CartXmlServiceImplTest` (2 test)

5. **`writesEmptyCartXml`** — serializza l'XML del carrello vuoto.
   *Prova manuale:* rimuovi tutte le righe da `carrello.html` → carrello vuoto, pannello checkout nascosto; `GET /api/cart` restituisce `<carrello>` senza elementi.
6. **`writesItemsWithAvailabilityAndEscaping`** — serializza righe con disponibilità ed escaping XML.
   *Prova manuale:* da admin crea un prodotto con nome contenente caratteri speciali, es. `Prodotto "Speciale" & Co`; aggiungilo al carrello → il nome è visualizzato correttamente e l'XML è ben formato (nessun errore di parsing).

#### `CheckoutServiceImplTest` (5 test)

7. **`reservesEachPurchasedQuantityBeforeCreatingOrder`** — prenota le quantità prima di creare l'ordine.
   *Prova manuale:* fai checkout di un prodotto con quantità 2 → ordine creato; in admin Jakarta la disponibilità (stock) del prodotto è diminuita di 2.
8. **`doesNotCreateOrderWhenInventoryCannotReserveTheRequestedQuantity`** — nessun ordine se la prenotazione stock fallisce.
   *Prova manuale:* metti 2 pezzi dello stesso prodotto nel carrello; da admin Jakarta porta lo stock a 1; fai checkout → errore, **nessun ordine** in `ordini.html` e carrello invariato.
9. **`releasesReservedStockWhenOrderSaveFails`** — rilascia lo stock prenotato se il salvataggio ordine fallisce.
   *Prova manuale:* non riproducibile dalla UI senza un guasto al DB Spring. Simulando un errore di salvataggio (DB non raggiungibile durante il checkout), verifica in admin Jakarta che lo stock **non** resti decrementato.
10. **`blocksCheckoutWhenPriceChangedSinceLastCartUpdate`** — blocca il checkout se il prezzo è cambiato dall'ultimo aggiornamento carrello.
    *Prova manuale:* procedura della sezione 3.3 — `carrello.html` aperto al prezzo P1, cambio prezzo da admin a P2 senza ricaricare, clicca **Concludi ordine** → atteso `409` con dettaglio delle variazioni.
11. **`createsOrderWithNewPricesWhenUserConfirms`** — crea l'ordine ai nuovi prezzi dopo la conferma.
    *Prova manuale:* nello stesso scenario, clicca **OK** sul messaggio → ordine creato con totale calcolato a P2, visibile in conferma e storico.

#### `CatalogProductXmlReaderTest` (3 test)

12. **`readsSingleProductDocument`** — lettura XML di un singolo prodotto.
    *Prova manuale:* apri il dettaglio di un prodotto da `index.html` → nome, prezzo, immagine e disponibilità corretti.
13. **`readsProductFromCatalogList`** — lettura del prodotto da una lista XML catalogo.
    *Prova manuale:* sfoglia l'elenco prodotti/categoria in `index.html` → i prodotti sono visualizzati correttamente.
14. **`rejectsDocumentsWithDoctype`** — rifiuta XML con DOCTYPE (parser StAX protetto).
    *Prova manuale:* non riproducibile dall'interfaccia (verifica di sicurezza del parser). Controllo alternativo via curl: invia a `/api/inventory/reservations` un body XML contenente DOCTYPE → atteso `400`.

#### `InventoryReservationXmlTest` (Spring, 1 test)

15. **`serializesProductIdsAndQuantitiesForCatalogReservation`** — serializza l'XML di prenotazione per il catalogo.
    *Prova manuale:* fai checkout con 2 prodotti a quantità diverse → in admin Jakarta gli stock di entrambi sono decrementati delle **quantità esatte**.

#### `OrderXmlWriterTest` (2 test)

16. **`writesEscapedOrderDetailXml`** — XML dettaglio ordine con escaping.
    *Prova manuale:* ordina il prodotto con nome contenente caratteri speciali (`&`, `<`, `"`) → in `conferma.html` e `ordini.html` il nome è mostrato correttamente.
17. **`writesHistoryRootWithMultipleOrders`** — XML storico con più ordini.
    *Prova manuale:* completa almeno 2 ordini → `ordini.html` elenca tutti gli ordini, dal più recente.

#### `PriceChangeErrorXmlTest` (1 test)

18. **`marshalsPriceChangeDetailsForFrontendConfirmation`** — XML 409 `PREZZI_MODIFICATI` per la conferma frontend.
    *Prova manuale:* scenario prezzo cambiato (sezione 3.3) → l'avviso mostra a video il dettaglio delle variazioni e i totali precedente/attuale, letti dal XML 409.

#### `Shop404CartOrdersApplicationTests` (1 test)

19. **`contextLoads`** — il context Spring si avvia.
    *Prova manuale:* avvia il servizio Spring Boot → avvio senza errori; `index.html` e `/api/cart` rispondono correttamente.

### 1.2 Backend Jakarta — `shop-product-catalog`

Comando:

```bash
cd shop-product-catalog
.\mvnw.cmd test            # Windows
sh mvnw test               # Git Bash
```

Risultato atteso al 2026-12-27: **7 test, 0 fallimenti**.

#### `ProductServiceReservationTest` (3 test)

1. **`reservesRequestedQuantitiesThroughDao`** — prenota le quantità richieste attraverso il DAO.
   *Prova manuale:* checkout con carrello di 2 prodotti → lo stock di entrambi è decrementato della quantità acquistata (verifica in admin Jakarta).
2. **`reportsInsufficientStockWithoutTreatingItAsDatabaseFailure`** — stock insufficiente restituito come indisponibilità, non come errore DB.
   *Prova manuale:* prova ad aggiungere al carrello una quantità maggiore dello stock → messaggio "Quantità richiesta superiore alla disponibilità", non un errore generico 500.
3. **`rejectsInvalidOrDuplicateReservationsBeforeDatabaseAccess`** — rifiuta prenotazioni vuote, duplicate o con quantità ≤ 0 prima di accedere al DB.
   *Prova manuale:* non riproducibile dalla UI (validazioni interne). Controllo via curl su `/api/inventory/reservations` con body `<prenotazione>` vuota, id duplicati o quantità 0 → atteso `400`.

#### `ProductXmlServiceImplTest` (3 test)

4. **`writesProductsXmlWithEscapingAndAvailability`** — XML prodotti con escaping e disponibilità.
   *Prova manuale:* in `index.html` i prodotti sono elencati con nomi corretti (anche con caratteri speciali) e disponibilità coerente: prodotti esauriti o disattivati non sono acquistabili.
5. **`writesSingleProductXml`** — XML del singolo prodotto.
   *Prova manuale:* dettaglio di un singolo prodotto da `index.html` → dati corretti.
6. **`writesCategoriesXml`** — XML delle categorie.
   *Prova manuale:* selezione di una categoria in `index.html` → vengono mostrati solo i prodotti di quella categoria.

#### `InventoryReservationXmlTest` (Jakarta, 1 test)

7. **`parsesProductIdsAndQuantitiesFromReservationXml`** — parsing XML prenotazione (id prodotto + quantità).
   *Prova manuale:* il checkout prenota le quantità esatte — confronta lo stock in admin Jakarta prima/dopo il checkout. In alternativa via curl: invia una prenotazione XML e verifica la variazione di stock.

---

## 2. Prove manuali backend (API)

Tutte le risposte API sono XML (`application/xml`) tranne `/health/db` (JSON) e le immagini (byte).

### 2.1 API pubbliche catalogo — Jakarta `:8081`

Base: `http://localhost:8081/shop404-product-catalog`

| # | Richiesta | Risultato atteso |
|---|---|---|
| 1 | `curl -s http://localhost:8081/shop404-product-catalog/api/categories` | XML `<categorie>` con le 5 categorie |
| 2 | `curl -s "http://localhost:8081/shop404-product-catalog/api/products/random?category=libri&limit=3"` | XML `<prodotti>` con max 3 prodotti della categoria `libri` |
| 3 | `curl -s "http://localhost:8081/shop404-product-catalog/api/products.xml?category=libri"` | Alias di #2 (lista prodotti) |
| 4 | `curl -s http://localhost:8081/shop404-product-catalog/api/products/1` | XML `<prodotto>` dettaglio con nome, prezzo, immagine, disponibilità |
| 5 | `curl -s http://localhost:8081/shop404-product-catalog/api/products/99999` | `404` XML `<errore><messaggio>...` |
| 6 | `curl -s http://localhost:8081/shop404-product-catalog/api/inesistente` | `404` XML dal fallback `/api/*` |
| 7 | `curl -s -X POST http://localhost:8081/shop404-product-catalog/api/categories` | `405` metodo non supportato |
| 8 | `curl -s http://localhost:8081/shop404-product-catalog/images/t-shirt.jpg -o /dev/null -w "%{http_code}\n"` | `200` e immagine binaria |
| 9 | `curl -s http://localhost:8081/shop404-product-catalog/images/inesistente.jpg -o /dev/null -w "%{http_code}\n"` | `404` |

### 2.2 Health check database — Jakarta

```bash
curl -s http://localhost:8081/shop404-product-catalog/health/db
# atteso 200: {"status":"UP","database":"shop404_product_catalog","products":25}
```

Prova negativa: fermare MySQL → atteso `503` con `{"status":"DOWN",...}`.

### 2.3 Prenotazione/rilascio inventario — Jakarta (endpoint interno)

Endpoint: `POST /api/inventory/reservations` e `POST /api/inventory/releases`.
Richiedono l'header `X-Shop404-Internal-Token` uguale a `SHOP404_CATALOG_INTERNAL_TOKEN` e body XML.

```bash
TOKEN="inserisci_qui_il_token_interno"
BODY='<prenotazione><elemento><idProdotto>1</idProdotto><quantita>1</quantita></elemento></prenotazione>'

# Prenotazione valida -> atteso 204
curl -s -o /dev/null -w "%{http_code}\n" -X POST \
  -H "X-Shop404-Internal-Token: $TOKEN" -H "Content-Type: application/xml" \
  --data "$BODY" \
  http://localhost:8081/shop404-product-catalog/api/inventory/reservations

# Rilascio (stesso body) -> atteso 204
curl -s -o /dev/null -w "%{http_code}\n" -X POST \
  -H "X-Shop404-Internal-Token: $TOKEN" -H "Content-Type: application/xml" \
  --data "$BODY" \
  http://localhost:8081/shop404-product-catalog/api/inventory/releases
```

Casi di errore da verificare:

| Prova | Atteso |
|---|---|
| Senza header token o token errato | `401` "Richiesta interna non autorizzata" |
| `Content-Type: application/json` | `415` "È richiesto XML" |
| Body XML con `<prenotazione>` vuota | `400` "almeno un prodotto" |
| Body con > 100 elementi | `400` "supera il limite di prodotti" |
| Body con id duplicato o quantità ≤ 0 | `400` "Dati della prenotazione non validi" |
| Quantità maggiore dello stock | `409` "Quantità non disponibile" |
| Release di prodotto inesistente | `404` |
| `GET`/`PUT`/`DELETE` sugli endpoint | `405` |

### 2.4 Admin Jakarta — login, CRUD, upload

Via UI (consigliato):

1. Aprire `http://localhost:8081/shop404-product-catalog/admin/products` → atteso redirect a `/admin/login`.
2. Login con le credenziali admin configurate → atteso redirect ad `/admin/products` con elenco prodotti.
3. **Nuovo prodotto**: `?action=new` → compilare modulo (nome, descrizione, prezzo, disponibilità, categoria, attiva) e caricare un'immagine (< 5 MB) → atteso salvataggio e prodotto visibile nel catalogo pubblico.
4. **Modifica**: `?action=edit&id=<id>` → cambiare prezzo/stock → atteso aggiornamento.
5. **Disattiva/riattiva**: azioni `deactivate`/`activate` → il prodotto sparisce/riappare nel catalogo pubblico.
6. **Logout**: `/admin/logout` → sessione invalidata; accesso successivo ad `/admin/products` → redirect login.

Via curl (equivalente):

```bash
BASE=http://localhost:8081/shop404-product-catalog
# Login (salva cookie di sessione)
curl -s -c cookies.txt -X POST --data "username=UTENTE_ADMIN&password=PASSWORD_ADMIN" $BASE/admin/login
# Elenco prodotti (HTML)
curl -s -b cookies.txt $BASE/admin/products
# Disattiva prodotto id=1
curl -s -b cookies.txt -X POST --data "action=deactivate&id=1" $BASE/admin/products
# Riattiva prodotto id=1
curl -s -b cookies.txt -X POST --data "action=activate&id=1" $BASE/admin/products
# Accesso senza login -> atteso redirect a /admin/login
curl -s -o /dev/null -w "%{http_code}\n" $BASE/admin/products
# Login con credenziali errate -> atteso 401
curl -s -o /dev/null -w "%{http_code}\n" -X POST --data "username=UTENTE_SBAGLIATO&password=SBAGLIATA" $BASE/admin/login
```

Ulteriori prove admin:

- Upload immagine > 5 MB → messaggio "L'immagine non può superare 5 MB".
- Prezzo non numerico o stock non valido → messaggio di validazione nel form.
- `?action=edit&id=99999` → `404`; `?action=edit&id=abc` → `400`.

### 2.5 API Spring — carrello, checkout, ordini `:8080`

Carrello:

```bash
# Carrello attivo (creato al primo accesso) -> XML `<carrello>` vuoto
curl -s http://localhost:8080/api/cart

# Aggiungi prodotto -> XML carrello aggiornato
curl -s -X POST -H "Content-Type: application/json" \
  -d '{"productId":1,"quantity":2}' http://localhost:8080/api/cart/items

# Modifica quantità -> XML carrello aggiornato
curl -s -X PUT -H "Content-Type: application/json" \
  -d '{"quantity":3}' http://localhost:8080/api/cart/items/1

# Rimuovi riga -> atteso 204
curl -s -o /dev/null -w "%{http_code}\n" -X DELETE http://localhost:8080/api/cart/items/1
```

Casi di errore carrello:

| Prova | Atteso |
|---|---|
| `POST /items` con `productId` inesistente | `404` |
| `POST /items` con prodotto disattivato | `400` "Prodotto non disponibile" |
| `POST /items` con quantità > stock | `400` "Quantità richiesta superiore alla disponibilità" |
| `POST /items` con JSON malformato o dati mancanti | `400` |
| `PUT /items/{id}` con `quantity` < 1 | `400` |
| `PUT`/`DELETE` su prodotto non nel carrello | `404` |
| `PUT /items/abc` (id non numerico) | `400` |

Checkout e ordini:

```bash
# Checkout con carrello pieno -> XML <ordine>
curl -s -X POST http://localhost:8080/api/checkout

# Checkout dopo conferma di nuovi prezzi
curl -s -X POST "http://localhost:8080/api/checkout?accettaModifichePrezzo=true"

# Storico ordini -> XML <ordini>
curl -s http://localhost:8080/api/orders

# Dettaglio ordine -> XML <ordine>
curl -s http://localhost:8080/api/orders/1
```

Casi di errore checkout/ordini:

| Prova | Atteso |
|---|---|
| `POST /api/checkout` con carrello vuoto | `400` "Il carrello è vuoto" |
| Checkout con prodotto disattivato/inesistente | `400` "Checkout bloccato: prodotti non disponibili (ids)"; righe restano nel carrello |
| Checkout con stock insufficiente in prenotazione | `400`; nessuna prenotazione residua (compensazione) |
| **Prezzo cambiato dall'ultimo caricamento carrello** | `409` con `<codice>PREZZI_MODIFICATI</codice>`, `<totalePrecedente>`, `<totaleAttuale>` e `<variazione>` per prodotto; il checkout riparte solo con `?accettaModifichePrezzo=true` |
| `GET /api/orders/abc` | `400` |
| `GET /api/orders/99999` | `404` |
| `Accept: application/json` su endpoint XML | `406` |

Procedura manuale per il caso **prezzo cambiato**:

1. Aggiungi un prodotto al carrello e apri `carrello.html` (prezzo P1 visualizzato).
2. Senza ricaricare la pagina, da admin Jakarta modifica il prezzo del prodotto (o aggiornalo nel DB catalogo).
3. Click su **Concludi ordine** → atteso `409 PREZZI_MODIFICATI` con dettaglio.
4. Ripeti il `POST` con `?accettaModifichePrezzo=true` → atteso ordine XML con il nuovo totale.

### 2.6 Proxy catalogo e immagini — Spring

```bash
curl -s http://localhost:8080/api/catalog/categories
curl -s "http://localhost:8080/api/catalog/products/random?category=libri&limit=2"
curl -s http://localhost:8080/api/catalog/products/1
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/images/t-shirt.jpg
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/api/catalog/images/t-shirt.jpg
```

Atteso: risposte identiche a quelle di Jakarta (proxy), immagini `200`.
Prova negativa: fermare Tomcat Jakarta → proxy e operazioni carrello/checkout rispondono `503`.

---

## 3. Prove manuali frontend

### 3.1 Catalogo — `http://localhost:8080/index.html`

- [ ] Le card prodotti vengono caricate con nome, prezzo, immagine e categoria.
- [ ] Selezione categoria → Solo prodotti della categoria.
- [ ] Ricerca testuale → filtri i risultati.
- [ ] Ordinamento (prezzo/nome) → ordine corretto.
- [ ] Dettaglio prodotto → nome, descrizione, prezzo, disponibilità, quantità.
- [ ] Immagini caricate correttamente (proxy `/images`).
- [ ] "Aggiungi al carrello" → contatore carrello aggiornato, messaggio di conferma.
- [ ] Tentativo di aggiungere prodotto non disponibile → messaggio di errore, nessuna aggiunta.

### 3.2 Carrello — `http://localhost:8080/carrello.html`

- [ ] Righe con prodotto, prezzo unitario, quantità, subtotale, disponibilità.
- [ ] Modifica quantità → subtotali e totale aggiornati.
- [ ] Quantità 0 o negativa → errore, quantità non modificata.
- [ ] Quantità > disponibilità → errore "Quantità richiesta superiore alla disponibilità".
- [ ] Rimozione riga → totale ricalcolato; carrello vuoto → pannello checkout nascosto.
- [ ] Totale coerente con la somma dei subtotali.

### 3.3 Checkout e conferma

**Happy path:**

1. Carrello con almeno un prodotto → pannello "Riepilogo ordine" con totale.
2. Click **Concludi ordine** → messaggio "Stiamo registrando il tuo ordine".
3. Redirect a `conferma.html?id=<id>` con "Grazie per il tuo acquisto!", totale e elenco prodotti.
4. Il carrello è ora vuoto; un nuovo carrello attivo è stato creato.
5. `ordini.html` mostra il nuovo ordine.

**Prodotto disattivato dopo l'aggiunta al carrello:**

1. Aggiungi prodotto, poi da admin Jakarta **disattiva** lo stesso prodotto.
2. Click **Concludi ordine** → atteso errore `400` con gli id dei prodotti non disponibili; il carrello conserva le righe.
3. Riattiva il prodotto da admin → riprova il checkout → ordine creato.

**Prezzo cambiato (nuova funzionalità):**

1. Apri `carrello.html` con prodotto al prezzo P1.
2. Senza ricaricare, da admin Jakarta cambia il prezzo del prodotto a P2.
3. Click **Concludi ordine** → atteso avviso con dettaglio "nome: P1 → P2", "Totale visualizzato" e "Nuovo totale".
4. Click **Annulla** → checkout annullato, messaggio "Checkout annullato", carrello riletto con prezzo P2.
5. Ripeti e click **OK** → ordine creato con totale calcolato a P2; conferma mostra il nuovo totale.

**Altro:**

- `conferma.html` senza `id` → errore "Ordine non disponibile."
- `conferma.html?id=99999` → errore dal backend.
- Refresh di `conferma.html` → il dettaglio viene riecuperato dal backend (nessuna cache locale).

### 3.4 Storico ordini — `http://localhost:8080/ordini.html`

- [ ] Elenco ordini dal più recente con data, stato, totale.
- [ ] Dettaglio ordine con righe prodotto.
- [ ] Azione "riaggiungi al carrello" → i prodotti tornano nel carrello attivo.

### 3.5 Admin Jakarta — effetti sul frontend pubblico

- [ ] Login admin → elenco prodotti.
- [ ] Creazione prodotto → visibile in `index.html` nella categoria scelta.
- [ ] Modifica prezzo → il nuovo prezzo è visibile nel catalogo e usato al checkout.
- [ ] Disattivazione prodotto → sparisce dal catalogo pubblico; se era nel carrello, il checkout viene bloccato (vedi 3.3).
- [ ] Upload immagine → immagine visibile nel catalogo; file > 5 MB respinto.
- [ ] Logout → le pagine admin successive richiedono login.

---

## 4. Scenario end-to-end consigliato (checklist ordinata)

1. Reset dati (sezione 5) e avvio stack.
2. `GET /health/db` → `UP`.
3. Catalogo: sfoglia categorie, ricerca, dettaglio prodotto.
4. Aggiungi 2 prodotti al carrello da `index.html`.
5. `carrello.html`: modifica quantità, verifica totali, rimuovi una riga.
6. Checkout → conferma ordine con dettaglio corretto.
7. `ordini.html`: verifica ordine presente; riaggiungi una riga al carrello.
8. Admin Jakarta: crea un prodotto con immagine → visibile in `index.html`.
9. Admin: disattiva un prodotto nel carrello → checkout bloccato `400` → riattiva → checkout OK.
10. Admin: cambia prezzo di un prodotto nel carrello senza ricaricare `carrello.html` → checkout `409` → prova **Annulla** e **OK**.
11. API negative: endpoint inesistenti (`404`), metodi non supportati (`405`), JSON malformato (`400`), catalogo spento (`503`).
12. Test automatici di entrambi i moduli → tutti verdi.

---

## 5. Reset dei dati di test

Backup prima di qualsiasi reset:

```bash
mysqldump -u root -p shop404_product_catalog > catalogo_backup.sql
mysqldump -u root -p shop404_cart_orders > orders_backup.sql
```

Reset completo (drop + ricreazione):

```bash
mysql -u root -p -e "DROP DATABASE IF EXISTS shop404_product_catalog; DROP DATABASE IF EXISTS shop404_cart_orders;"
mysql -u root -p < shop-product-catalog/src/main/resources/sql/schema.sql
mysql -u root -p < shop-product-catalog/src/main/resources/sql/seed.sql
mysql -u root -p < shop404-cart-orders/src/main/resources/schema.sql
```

Stato atteso dopo reset: catalogo con 5 categorie e 25 prodotti; carrelli/ordini vuoti.

Per un database esistente creato con una versione precedente dello schema Spring, applicare `shop404-cart-orders/src/main/resources/database/migration-rm-anonymous-key.sql`.

## 6. Validazione XML (opzionale)

Le risposte XML possono essere validate contro gli XSD in `shop404-cart-orders/src/main/resources/static/xml/` (`carrello.xsd`, `prodotti.xsd`):

```bash
curl -s http://localhost:8080/api/cart -o carrello.xml
xmllint --noout --schema shop404-cart-orders/src/main/resources/static/xml/carrello.xsd carrello.xml
```
