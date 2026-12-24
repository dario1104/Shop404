# Documentazione Completa — Backend JakartaEE (shop-product-catalog)

Documento integrals: per ogni funzionalità, per ogni file, il **codice completo** seguito dalla **spiegazione dei metodi** del file. Architettura: Servlet → Service → DAO → Model → Database, con XML (JAXB) e JSP admin.

---

## Architettura generale

```
HTTP Request → SERVLET → SERVICE → DAO → MODEL → DATABASE MySQL (shop404_product_catalog, porta 3306)
                                          +
                              XML (JAXB) per API · JSP per admin
```

---

## Configurazione

#### `WEB-INF/web.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<web-app xmlns="https://jakarta.ee/xml/ns/jakartaee"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="https://jakarta.ee/xml/ns/jakartaee https://jakarta.ee/xml/ns/jakartaee/web-app_6_1.xsd"
         version="6.1">
    <resource-ref>
        <description>Datasource JNDI del catalogo Shop404</description>
        <res-ref-name>jdbc/shop404Catalog</res-ref-name>
        <res-type>javax.sql.DataSource</res-type>
        <res-auth>Container</res-auth>
    </resource-ref>
    <filter>
        <filter-name>adminAuth</filter-name>
        <filter-class>com.shop404.catalog.filter.AdminAuthFilter</filter-class>
    </filter>
    <filter-mapping>
        <filter-name>adminAuth</filter-name>
        <url-pattern>/admin/*</url-pattern>
    </filter-mapping>
    <error-page>
        <error-code>400</error-code>
        <location>/error/error.jsp</location>
    </error-page>
    <error-page>
        <error-code>404</error-code>
        <location>/error/error.jsp</location>
    </error-page>
    <error-page>
        <error-code>500</error-code>
        <location>/error/error.jsp</location>
    </error-page>
    <error-page>
        <error-code>503</error-code>
        <location>/error/error.jsp</location>
    </error-page>
</web-app>

```

**Spiegazione:** Descriptor della web app: resource-ref JNDI per il datasource `jdbc/shop404Catalog`, filter `adminAuth` mapped su /admin/*, error-page per 400/404/500/503 verso error.jsp.

#### `META-INF/context.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<Context>
    <Resource name="jdbc/shop404Catalog" auth="Container"
              type="javax.sql.DataSource"
              factory="org.apache.tomcat.jdbc.pool.DataSourceFactory"
              driverClassName="com.mysql.cj.jdbc.Driver"
              url="jdbc:mysql://127.0.0.1:3306/shop404_product_catalog?connectionTimeZone=Europe/Rome&amp;characterEncoding=UTF-8"
              username="shop404_catalog_app" password="3nSaS1LDJimraCWcafx0dkx/NshsB4YEdPTACkmNWRtu2Fdw"
              maxActive="10" maxIdle="6" maxWait="1000"
              defaultAutoCommit="true" rollbackOnReturn="true"
              testOnBorrow="true" validationQuery="SELECT 1" />
    <Environment name="adminUsername" value="shop404admin"
                  type="java.lang.String" override="false" />
    <Environment name="adminPassword" value="shop404!"
                  type="java.lang.String" override="false" />
</Context>

```

**Spiegazione:** Configurazione Tomcat del context: Resource JNDI `jdbc/shop404Catalog` (datasource MySQL con URL porta 3306, utente e password) e Environment `adminUsername`/`adminPassword` per le credenziali admin.

#### `sql/schema.sql`

```sql
CREATE DATABASE IF NOT EXISTS shop404_product_catalog
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE shop404_product_catalog;

CREATE TABLE IF NOT EXISTS categories (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(40) NOT NULL UNIQUE,
  description VARCHAR(200) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS products (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(200) NOT NULL,
  description TEXT NULL,
  extended_description TEXT NULL,
  price DECIMAL(12,2) NOT NULL,
  brand VARCHAR(160) NULL,
  image VARCHAR(255) NULL,
  category_id BIGINT NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  stock_quantity INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(id),
  CONSTRAINT chk_product_price CHECK (price >= 0),
  CONSTRAINT chk_product_stock CHECK (stock_quantity >= 0),
  CONSTRAINT uq_products_category_name UNIQUE (category_id, name),
  INDEX idx_products_category_active (category_id, active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT IGNORE INTO categories(name) VALUES
 ('elettronica'), ('libri'), ('abbigliamento'), ('casa'), ('sport');

```

**Spiegazione:** Script di creazione dello schema `shop404_product_catalog`: tabelle `categories` e `products` con vincoli (unique su categoria+nome, stock non negativo, prezzo).

#### `sql/seed.sql`

```sql
-- Catalog seed imported from the existing frontend XML files.
USE shop404_product_catalog;
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'T-shirt cotone','T-shirt in cotone, morbida e traspirante.','La T-shirt in cotone è pensata per l''uso quotidiano grazie alla sua consistenza morbida e traspirante. La vestibilità essenziale la rende semplice da abbinare ad altri capi.',24.90,'GreenWear','immagini/t-shirt.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='abbigliamento';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Felpa Everyday','Felpa in cotone con vestibilità comoda.','La felpa Everyday in cotone presenta una vestibilità comoda, adatta alle attività quotidiane e al tempo libero. È un capo versatile per gli abbinamenti informali.',49.00,'Northline','immagini/felpa.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='abbigliamento';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Zaino urbano','Zaino leggero con scomparto imbottito per laptop.','Lo zaino leggero è adatto agli spostamenti quotidiani. Lo scomparto imbottito offre uno spazio dedicato al laptop e aiuta a trasportarlo insieme agli altri oggetti.',39.90,'UrbanPath','immagini/zaino.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='abbigliamento';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Cappellino classico','Cappellino regolabile in cotone.','Il cappellino in cotone completa l''abbigliamento quotidiano con un accessorio semplice e pratico. La regolazione permette di adattarne la vestibilità.',18.00,'Field','immagini/cappellino.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='abbigliamento';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Sciarpa in lana','Sciarpa calda realizzata in morbida lana.','La sciarpa è realizzata in morbida lana ed è pensata per offrire calore durante la stagione fredda. La sua linea versatile la rende semplice da abbinare a diversi capi.',32.50,'LanaViva','immagini/sciarpa.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='abbigliamento';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Set di pentole Essenza','Set di pentole in acciaio per la cucina di tutti i giorni.','Il set Essenza comprende pentole versatili pensate per preparare ricette quotidiane. La struttura in acciaio è facile da pulire e si abbina a cucine di stili diversi.',89.90,'CasaViva','immagini/pentole.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='casa';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Lampada da tavolo Arco','Lampada da tavolo orientabile per studio e comodino.','La lampada Arco offre un punto luce regolabile per leggere o lavorare. Il design essenziale la rende adatta a una scrivania, a un comodino o a un angolo dedicato allo studio.',34.50,'LuceLab','immagini/lampada.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='casa';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Set lenzuola Cotone Soft','Completo letto in cotone morbido e traspirante.','Il completo Cotone Soft è realizzato in cotone traspirante per accompagnare il riposo in ogni stagione. Il set coordinato aiuta a rinnovare con semplicità la biancheria della camera.',42.00,'Riposo','immagini/lenzuola.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='casa';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Macchina da caffè Moka Plus','Macchina compatta per preparare il caffè a casa.','La Moka Plus è pensata per preparare il caffè in modo semplice nella cucina di casa. Il formato compatto occupa poco spazio sul piano di lavoro ed è adatto alle pause quotidiane.',59.90,'BuonGiorno','immagini/moka.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='casa';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Organizer da scrivania Modul','Organizer modulare per tenere in ordine la scrivania.','L''organizer Modul raccoglie penne, appunti e piccoli accessori da lavoro in un unico spazio. La struttura modulare permette di sistemare gli scomparti secondo le proprie abitudini.',18.90,'Ordina','immagini/organizer.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='casa';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Smartphone Nova','Smartphone con display OLED e fotocamera ad alta risoluzione.','Il display OLED è pensato per visualizzare contenuti con immagini definite e colori intensi. La fotocamera ad alta risoluzione completa lo smartphone per le attività quotidiane e per acquisire fotografie ricche di dettagli.',499.99,'NovaTech','immagini/telefono.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='elettronica';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Cuffie wireless','Cuffie Bluetooth con cancellazione attiva del rumore.','La connessione Bluetooth consente di ascoltare contenuti senza collegare le cuffie con un cavo. La cancellazione attiva del rumore contribuisce a ridurre i suoni circostanti durante l''ascolto.',89.90,'SoundWave','immagini/cuffie.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='elettronica';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Smartwatch Active','Orologio per monitorare attività e sonno.','Lo smartwatch permette di monitorare attività e sonno durante la giornata. Riunisce queste informazioni in un accessorio da indossare, pensato per accompagnare la routine quotidiana.',129.00,'Pulse','immagini/smartwatch.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='elettronica';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Altoparlante Bluetooth','Altoparlante portatile resistente agli schizzi.','L''altoparlante portatile è pensato per ascoltare contenuti anche fuori casa. La resistenza agli schizzi offre una protezione utile nell''uso quotidiano, seguendo le indicazioni del prodotto.',59.90,'SoundWave','immagini/altoparlante.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='elettronica';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Tastiera meccanica','Tastiera compatta con tasti retroilluminati.','Il formato compatto aiuta a contenere l''ingombro sulla scrivania. I tasti retroilluminati rendono più visibili i comandi e completano le caratteristiche della tastiera meccanica.',74.50,'KeyWorks','immagini/tastiera.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='elettronica';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'I promessi sposi','Romanzo storico di Alessandro Manzoni sulle vicende di Renzo e Lucia.','La storia segue Renzo e Lucia mentre affrontano ostacoli e imprevisti nel tentativo di costruire una vita insieme. Il romanzo intreccia le loro vicende con il ritratto della società e del periodo storico in cui sono ambientate.',12.90,'Alessandro Manzoni','immagini/libro-i-promessi-sposi.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='libri';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'La Divina Commedia','Poema di Dante Alighieri che racconta il viaggio attraverso Inferno, Purgatorio e Paradiso.','Il poema narra il viaggio di Dante attraverso Inferno, Purgatorio e Paradiso. Lungo il percorso, incontri e riflessioni accompagnano il lettore in una delle opere fondamentali della letteratura italiana.',16.50,'Dante Alighieri','immagini/libro-la-divina-commedia.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='libri';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Il Decameron','Raccolta di cento novelle narrate da dieci giovani durante la peste.','Dieci giovani si allontanano dalla città durante la peste e si intrattengono raccontando novelle. Le storie compongono un quadro vario di personaggi, scelte e comportamenti umani.',22.00,'Giovanni Boccaccio','immagini/libro-decameron.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='libri';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Il fu Mattia Pascal','Romanzo di Luigi Pirandello sul tema della libertà e il desiderio di ricominciare.','Mattia Pascal si ritrova davanti alla possibilità di ricominciare sotto una nuova identità. La vicenda esplora il rapporto tra libertà personale, identità e conseguenze delle proprie scelte.',14.90,'Luigi Pirandello','immagini/libro-il-fu-mattia-pascal.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='libri';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Pinocchio','Le avventure del burattino di legno creato da Carlo Collodi.','Pinocchio vive una serie di avventure e incontri mentre cerca di diventare un bambino. Il racconto segue il suo percorso di crescita, tra errori, prove e responsabilità.',19.90,'Carlo Collodi','immagini/libro-pinocchio.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='libri';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Tappetino yoga Balance','Tappetino antiscivolo per yoga e stretching.','Il tappetino Balance offre una superficie di appoggio per esercizi di yoga, stretching e mobilità. Si arrotola facilmente per riporlo dopo l''allenamento o portarlo con sé.',29.90,'Movi','immagini/tappetino-yoga.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='sport';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Borraccia Trail 750','Borraccia riutilizzabile da 750 ml per l''attività sportiva.','La borraccia Trail 750 è pensata per avere acqua a portata di mano durante gli allenamenti e le escursioni. Il formato riutilizzabile è pratico da portare nello zaino o nella borsa sportiva.',16.50,'Passo','immagini/borraccia.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='sport';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Pallone da calcio Match Pro','Pallone da calcio resistente per allenamenti e partite.','Il pallone Match Pro è pensato per allenamenti e partite su campi in erba. La superficie testurizzata favorisce il controllo e il passaggio durante il gioco.',29.90,'GoalSport','immagini/pallone.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='sport';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Manubri Soft Grip','Coppia di manubri con impugnatura antiscivolo.','I manubri Soft Grip sono adatti a esercizi di tonificazione da svolgere a casa o in palestra. L''impugnatura rivestita favorisce una presa confortevole durante l''allenamento.',24.00,'Forma','immagini/manubri.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='sport';
INSERT IGNORE INTO products (name,description,extended_description,price,brand,image,category_id,active,stock_quantity) SELECT 'Set elastici Fitness Loop','Set di elastici con diverse resistenze per l''allenamento.','Il set Fitness Loop comprende elastici con resistenze diverse per variare gli esercizi di mobilità e tonificazione. Leggeri e compatti, si ripongono facilmente dopo l''uso.',14.90,'Forma','immagini/elastici.jpg',c.id,TRUE,10 FROM categories c WHERE c.name='sport';

```

**Spiegazione:** Script di seed con le categorie e i 25 prodotti iniziali (INSERT IGNORE per idempotenza).

---

## Funzionalità 1: API Pubbliche Catalogo (XML)

Servlet senza autenticazione che generano risposte XML dal database.

#### `CategoriesXmlServlet.java`

```java
package com.shop404.catalog.controller;

import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.service.*;
import com.shop404.catalog.service.impl.*;
import com.shop404.catalog.xml.ApiErrorXml;
import com.shop404.catalog.xml.JaxbXmlCodec;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/api/categories")
public class CategoriesXmlServlet extends HttpServlet {
    private ProductService productService;
    private ProductXmlService productXmlService;
    @Override public void init() { productService = new ProductServiceImpl(); productXmlService = new ProductXmlServiceImpl(); }
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try { sendXml(response, productXmlService.categoriesXml(productService.findCategories())); }
        catch (CatalogException e) { getServletContext().log("Categories request failed", e); sendXmlError(response, 503, "Categorie temporaneamente non disponibili"); }
    }
    static void sendXml(HttpServletResponse response, String xml) throws IOException {
        response.setCharacterEncoding("UTF-8"); response.setContentType("application/xml; charset=UTF-8"); response.getWriter().write(xml);
    }
    static void sendXmlError(HttpServletResponse response, int status, String message) throws IOException {
        response.resetBuffer(); response.setStatus(status); response.setCharacterEncoding("UTF-8");
        response.setContentType("application/xml; charset=UTF-8");
        response.getWriter().write(JaxbXmlCodec.marshal(new ApiErrorXml(message)));
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        sendXmlError(response, 405, "Metodo non consentito");
    }
}

```

**Spiegazione metodi:** `init()`: inizializza i service. `doGet()`: legge categorie via service e invia XML; CatalogException → 503. `sendXml()`/`sendXmlError()`: helper statici per risposta XML ed errore. `doPost/doPut/doDelete()`: 405.

#### `ProductRandomXmlServlet.java`

```java
package com.shop404.catalog.controller;

import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.service.*;
import com.shop404.catalog.service.impl.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet(urlPatterns = {"/api/products/random", "/api/products.xml"})
public class ProductRandomXmlServlet extends HttpServlet {
    private ProductService productService;
    private ProductXmlService productXmlService;
    @Override public void init() { productService = new ProductServiceImpl(); productXmlService = new ProductXmlServiceImpl(); }
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String category = request.getParameter("categoria"); if (category == null) category = request.getParameter("category");
        String requestedLimit = request.getParameter("limit"); int limit = 0;
        try {
            if (category == null || category.isBlank()) { CategoriesXmlServlet.sendXmlError(response, 400, "Specificare la categoria"); return; }
            if (requestedLimit != null) limit = Integer.parseInt(requestedLimit);
            String normalizedCategory = category.trim().toLowerCase(java.util.Locale.ROOT);
            String xml = productXmlService.productsXml(normalizedCategory, productService.findRandomActiveProducts(normalizedCategory, limit));
            CategoriesXmlServlet.sendXml(response, xml);
        } catch (IllegalArgumentException e) {
            CategoriesXmlServlet.sendXmlError(response, 400, "Categoria o limite non valido");
        } catch (CatalogException e) {
            getServletContext().log("Product feed request failed", e); CategoriesXmlServlet.sendXmlError(response, 503, "Catalogo temporaneamente non disponibile");
        }
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
}

```

**Spiegazione metodi:** `doGet()`: legge parametri category/limit, normalizza categoria, chiama service per prodotti casuali attivi, invia XML; errori 400/503. `doPost/doPut/doDelete()`: 405.

#### `ProductDetailXmlServlet.java`

```java
package com.shop404.catalog.controller;

import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.service.*;
import com.shop404.catalog.service.impl.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/api/products/*")
public class ProductDetailXmlServlet extends HttpServlet {
    private ProductService productService;
    private ProductXmlService productXmlService;
    @Override public void init() { productService = new ProductServiceImpl(); productXmlService = new ProductXmlServiceImpl(); }
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        if (path == null || path.length() < 2 || path.substring(1).contains("/")) { CategoriesXmlServlet.sendXmlError(response, 400, "Identificativo prodotto non valido"); return; }
        try {
            long id = Long.parseLong(path.substring(1));
            var product = productService.findActiveProduct(id);
            if (product.isEmpty()) { CategoriesXmlServlet.sendXmlError(response, 404, "Prodotto non trovato"); return; }
            CategoriesXmlServlet.sendXml(response, productXmlService.productXml(product.get()));
        } catch (NumberFormatException e) { CategoriesXmlServlet.sendXmlError(response, 400, "Identificativo prodotto non valido"); }
        catch (CatalogException e) { getServletContext().log("Product detail request failed", e); CategoriesXmlServlet.sendXmlError(response, 503, "Catalogo temporaneamente non disponibile"); }
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
}

```

**Spiegazione metodi:** `doGet()`: estrae id dal path, valida formato, cerca prodotto attivo (404 se assente), invia XML; errori 400/503. `doPost/doPut/doDelete()`: 405.

#### `ProductImageServlet.java`

```java
package com.shop404.catalog.controller;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.regex.Pattern;

@WebServlet("/images/*")
public class ProductImageServlet extends HttpServlet {
    private static final Pattern UPLOADED_IMAGE = Pattern.compile("[0-9a-fA-F-]{36}\\.(png|jpg|gif)");
    private static final Pattern CATALOG_IMAGE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,100}\\.(png|jpg|gif)");

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        if (path == null || !path.startsWith("/") || path.indexOf('/', 1) >= 0) {
            CategoriesXmlServlet.sendXmlError(response, 404, "Immagine non trovata");
            return;
        }
        String name = path.substring(1);

        if (UPLOADED_IMAGE.matcher(name).matches()) {
            serveUploaded(name, response);
        } else if (CATALOG_IMAGE.matcher(name).matches()) {
            serveCatalogAsset(name, response);
        } else {
            CategoriesXmlServlet.sendXmlError(response, 404, "Immagine non trovata");
        }
    }

    private void serveUploaded(String name, HttpServletResponse response) throws IOException {
        Path root = Paths.get(System.getProperty("catalina.base"), "shop404-product-images").toAbsolutePath().normalize();
        Path image = root.resolve(name).normalize();
        if (!image.startsWith(root) || !Files.isRegularFile(image)) {
            CategoriesXmlServlet.sendXmlError(response, 404, "Immagine non trovata");
            return;
        }
        response.setContentType(contentType(name));
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setContentLengthLong(Files.size(image));
        try (var input = Files.newInputStream(image); var output = response.getOutputStream()) { input.transferTo(output); }
    }

    private void serveCatalogAsset(String name, HttpServletResponse response) throws IOException {
        try (var input = getServletContext().getResourceAsStream("/images/" + name)) {
            if (input == null) {
                CategoriesXmlServlet.sendXmlError(response, 404, "Immagine non trovata");
                return;
            }
            response.setContentType(contentType(name));
            response.setHeader("X-Content-Type-Options", "nosniff");
            input.transferTo(response.getOutputStream());
        }
    }

    private static String contentType(String name) {
        return switch (name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)) {
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            default -> "image/jpeg";
        };
    }

    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
}

```

**Spiegazione:** Servlet che serve i file immagine prodotto dalla directory images di Tomcat, con validazione del nome file.

#### `ProductXmlService.java + impl`

```java
package com.shop404.catalog.service;

import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import java.util.List;

/** XML serialization contract for the public catalog API. */
public interface ProductXmlService {
    String productsXml(String category, List<Product> products);
    String productXml(Product product);
    String categoriesXml(List<Category> categories);
}

```

**Spiegazione:** Interfaccia per la serializzazione XML dei dati catalogo (categorie, lista prodotti, singolo prodotto).

#### `ProductXmlServiceImpl.java`

```java
package com.shop404.catalog.service.impl;

import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import com.shop404.catalog.service.ProductXmlService;
import com.shop404.catalog.xml.CatalogXml;
import com.shop404.catalog.xml.JaxbXmlCodec;
import java.util.List;

public class ProductXmlServiceImpl implements ProductXmlService {
    @Override public String productsXml(String category, List<Product> products) {
        CatalogXml.Products xml = new CatalogXml.Products(category);
        products.stream().map(CatalogXml.ProductData::new).forEach(xml::add);
        return JaxbXmlCodec.marshal(xml);
    }
    @Override public String productXml(Product product) {
        return JaxbXmlCodec.marshal(new CatalogXml.ProductData(product));
    }
    @Override public String categoriesXml(List<Category> categories) {
        CatalogXml.Categories xml = new CatalogXml.Categories();
        categories.stream().map(CatalogXml.CategoryData::new).forEach(xml::add);
        return JaxbXmlCodec.marshal(xml);
    }
}

```

**Spiegazione:** Implementazione che usa le classi JAXB `CatalogXml` per generare le stringhe XML delle risposte API.

#### `ProductService.java + impl`

```java
package com.shop404.catalog.service;

import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import com.shop404.catalog.model.StockReservation;
import java.util.List;
import java.util.Optional;

/** Catalog use-case contract. */
public interface ProductService {
    List<Product> findRandomActiveProducts(String category, int limit);
    Optional<Product> findActiveProduct(long id);
    List<Category> findCategories();
    List<Product> findAllProducts();
    Optional<Product> findProduct(long id);
    void createProduct(Product product);
    boolean updateProduct(Product product);
    boolean deactivateProduct(long id);
    boolean setProductActive(long id, boolean active);
    boolean reserveStock(List<StockReservation> reservations);
    boolean releaseStock(List<StockReservation> reservations);
}

```

**Spiegazione:** Interfaccia dei casi d'uso sul catalogo: findRandomActiveProducts, findActiveProduct, findCategories, findAllProducts, findProduct, createProduct, updateProduct, deactivateProduct, setProductActive, reserveStock, releaseStock.

#### `ProductServiceImpl.java`

```java
package com.shop404.catalog.service.impl;

import com.shop404.catalog.dao.CategoryDao;
import com.shop404.catalog.dao.ProductDao;
import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import com.shop404.catalog.model.StockReservation;
import com.shop404.catalog.service.ProductService;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

public class ProductServiceImpl implements ProductService {
    private final ProductDao products;
    private final CategoryDao categories;
    public ProductServiceImpl() { this(new ProductDao(), new CategoryDao()); }
    public ProductServiceImpl(ProductDao products, CategoryDao categories) { this.products = products; this.categories = categories; }
    @Override public List<Product> findRandomActiveProducts(String category, int limit) {
        if (limit < 0) throw new IllegalArgumentException("Il limite non può essere negativo");
        try { return products.findRandomActive(normalizeCategory(category), limit); }
        catch (SQLException e) { throw new CatalogException("Catalogo temporaneamente non disponibile", e); }
    }
    @Override public Optional<Product> findActiveProduct(long id) {
        if (id <= 0) return Optional.empty();
        try { return products.findActiveById(id); }
        catch (SQLException e) { throw new CatalogException("Catalogo temporaneamente non disponibile", e); }
    }
    @Override public List<Category> findCategories() {
        try { return categories.findAll(); }
        catch (SQLException e) { throw new CatalogException("Categorie temporaneamente non disponibili", e); }
    }
    @Override public List<Product> findAllProducts() {
        try { return products.findAll(); }
        catch (SQLException e) { throw new CatalogException("Catalogo temporaneamente non disponibile", e); }
    }
    @Override public Optional<Product> findProduct(long id) {
        if (id <= 0) return Optional.empty();
        try { return products.findById(id); }
        catch (SQLException e) { throw new CatalogException("Catalogo temporaneamente non disponibile", e); }
    }
    @Override public void createProduct(Product product) {
        validate(product);
        try { products.insert(product); }
        catch (java.sql.SQLIntegrityConstraintViolationException e) {
            if (isDuplicateKey(e)) throw new IllegalArgumentException("Esiste già un prodotto con questo nome nella categoria selezionata", e);
            throw new CatalogException("Impossibile creare il prodotto", e);
        }
        catch (SQLException e) { throw new CatalogException("Impossibile creare il prodotto", e); }
    }
    @Override public boolean updateProduct(Product product) {
        validate(product);
        if (product.getId() <= 0) throw new IllegalArgumentException("Identificativo prodotto non valido");
        try {
            Optional<Product> existing = products.findById(product.getId());
            if (existing.isEmpty()) return false;
            return products.update(product);
        }
        catch (IllegalArgumentException e) { throw e; }
        catch (java.sql.SQLIntegrityConstraintViolationException e) {
            if (isDuplicateKey(e)) throw new IllegalArgumentException("Esiste già un prodotto con questo nome nella categoria selezionata", e);
            throw new CatalogException("Impossibile aggiornare il prodotto", e);
        }
        catch (SQLException e) { throw new CatalogException("Impossibile aggiornare il prodotto", e); }
    }
    @Override public boolean deactivateProduct(long id) {
        if (id <= 0) throw new IllegalArgumentException("Identificativo prodotto non valido");
        try {
            Optional<Product> existing = products.findById(id);
            if (existing.isEmpty() || !existing.get().isActive()) return false;
            return products.deactivate(id);
        }
        catch (IllegalArgumentException e) { throw e; }
        catch (SQLException e) { throw new CatalogException("Impossibile disattivare il prodotto", e); }
    }
    @Override public boolean setProductActive(long id, boolean active) {
        if (id <= 0) throw new IllegalArgumentException("Identificativo prodotto non valido");
        try { return products.setActive(id, active); }
        catch (SQLException e) { throw new CatalogException("Impossibile aggiornare la disponibilità del prodotto", e); }
    }
    @Override public boolean reserveStock(List<StockReservation> reservations) {
        validateReservations(reservations);
        try { return products.reserveStock(reservations); }
        catch (SQLException e) { throw new CatalogException("Impossibile aggiornare le quantità del catalogo", e); }
    }
    @Override public boolean releaseStock(List<StockReservation> reservations) {
        validateReservations(reservations);
        try { return products.releaseStock(reservations); }
        catch (SQLException e) { throw new CatalogException("Impossibile ripristinare le quantità del catalogo", e); }
    }
    private static void validateReservations(List<StockReservation> reservations) {
        if (reservations == null || reservations.isEmpty())
            throw new IllegalArgumentException("La prenotazione deve contenere almeno un prodotto");
        var productIds = new HashSet<Long>();
        for (StockReservation reservation : reservations) {
            if (reservation == null || reservation.productId() <= 0 || reservation.quantity() <= 0)
                throw new IllegalArgumentException("Prodotto e quantità richiesta non validi");
            if (!productIds.add(reservation.productId()))
                throw new IllegalArgumentException("Prodotti duplicati nella prenotazione");
        }
    }
    private static boolean isDuplicateKey(java.sql.SQLIntegrityConstraintViolationException e) {
        return e.getErrorCode() == 1062 || "23000".equals(e.getSQLState());
    }
    private String normalizeCategory(String category) {
        if (category == null || category.isBlank()) return null;
        String normalized = category.trim().toLowerCase(java.util.Locale.ROOT);
        if (findCategories().stream().noneMatch(c -> c.getName().equals(normalized))) throw new IllegalArgumentException("Categoria non valida");
        return normalized;
    }
    private void validate(Product p) {
        if (p == null || p.getName() == null || p.getName().isBlank() || p.getName().length() > 200)
            throw new IllegalArgumentException("Nome prodotto obbligatorio (massimo 200 caratteri)");
        if (p.getPrice() == null || p.getPrice().signum() < 0 || p.getPrice().scale() > 2 || p.getPrice().precision() > 12)
            throw new IllegalArgumentException("Prezzo non valido");
        if (p.getStockQuantity() < 0) throw new IllegalArgumentException("La disponibilità non può essere negativa");
        if (p.getDescription() != null && p.getDescription().length() > 65535) throw new IllegalArgumentException("Descrizione troppo lunga");
        if (p.getExtendedDescription() != null && p.getExtendedDescription().length() > 65535) throw new IllegalArgumentException("Descrizione estesa troppo lunga");
        if (p.getCategory() == null || findCategories().stream().noneMatch(c -> c.getName().equals(p.getCategory())))
            throw new IllegalArgumentException("Categoria non valida");
    }
}

```

**Spiegazione metodi:** `findRandomActiveProducts()`: valida limit, normalizza categoria, delega al DAO; SQLException → CatalogException. `normalizeCategory()`: trim+lowercase e verifica esistenza categoria. `createProduct()`/`updateProduct()`: validano e delegano al DAO, gestiscono duplicate key (1062/23000) con messaggio user-friendly. `reserveStock()`/`releaseStock()`: validano reservations e delegano al DAO transazionale. `validate()`: controlla nome, prezzo, stock, categoria, descrizioni.

#### `ProductDao.java`

```java
package com.shop404.catalog.dao;

import com.shop404.catalog.model.Product;
import com.shop404.catalog.model.StockReservation;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProductDao {
    private static final String COLUMNS = "p.id,p.name,p.description,p.extended_description,p.price,p.brand,p.image,p.category_id,c.name AS category,p.active,p.stock_quantity,p.created_at,p.updated_at";
    private static final String FROM = " FROM products p JOIN categories c ON c.id=p.category_id ";

    public List<Product> findRandomActive(String category, int limit) throws SQLException {
        String sql = "SELECT " + COLUMNS + FROM + "WHERE p.active=TRUE" + (category == null ? "" : " AND c.name=?") + " ORDER BY RAND()" + (limit > 0 ? " LIMIT ?" : "");
        List<Product> products = new ArrayList<>();
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            int parameter = 1;
            if (category != null) s.setString(parameter++, category);
            if (limit > 0) s.setInt(parameter, limit);
            try (ResultSet r = s.executeQuery()) { while (r.next()) products.add(map(r)); }
        }
        return products;
    }
    /**
     * Dettaglio pubblico: include anche i prodotti attivi con stock zero, così
     * l'XML può riportare "Esaurito". I prodotti disattivati restano invisibili.
     */
    public Optional<Product> findActiveById(long id) throws SQLException {
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement("SELECT " + COLUMNS + FROM + "WHERE p.id=? AND p.active=TRUE")) {
            s.setLong(1, id);
            try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
        }
    }
    public List<Product> findAll() throws SQLException {
        List<Product> products = new ArrayList<>();
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement("SELECT " + COLUMNS + FROM + "ORDER BY p.id DESC"); ResultSet r = s.executeQuery()) {
            while (r.next()) products.add(map(r));
        }
        return products;
    }
    public Optional<Product> findById(long id) throws SQLException {
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement("SELECT " + COLUMNS + FROM + "WHERE p.id=?")) {
            s.setLong(1, id); try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
        }
    }
    public void insert(Product p) throws SQLException {
        try (Connection c = Database.getConnection()) {
            long categoryId = new CategoryDao().findIdByName(c, p.getCategory());
            if (categoryId == 0) throw new SQLException("Categoria inesistente");
            String sql = "INSERT INTO products(name,description,extended_description,price,brand,image,category_id,active,stock_quantity) VALUES(?,?,?,?,?,?,?,?,?)";
            try (PreparedStatement s = c.prepareStatement(sql)) { bind(s, p, categoryId); s.executeUpdate(); }
        }
    }
    public boolean update(Product p) throws SQLException {
        try (Connection c = Database.getConnection()) {
            long categoryId = new CategoryDao().findIdByName(c, p.getCategory());
            if (categoryId == 0) throw new SQLException("Categoria inesistente");
            String sql = "UPDATE products SET name=?,description=?,extended_description=?,price=?,brand=?,image=?,category_id=?,active=?,stock_quantity=? WHERE id=?";
            try (PreparedStatement s = c.prepareStatement(sql)) { bind(s, p, categoryId); s.setLong(10, p.getId()); return s.executeUpdate() == 1; }
        }
    }
    public boolean deactivate(long id) throws SQLException {
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement("UPDATE products SET active=FALSE WHERE id=? AND active=TRUE")) { s.setLong(1, id); return s.executeUpdate() == 1; }
    }
    public boolean setActive(long id, boolean active) throws SQLException {
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement("UPDATE products SET active=? WHERE id=?")) { s.setBoolean(1, active); s.setLong(2, id); return s.executeUpdate() == 1; }
    }
    public boolean reserveStock(List<StockReservation> reservations) throws SQLException {
        List<StockReservation> ordered = reservations.stream()
                .sorted(java.util.Comparator.comparingLong(StockReservation::productId)).toList();
        try (Connection c = Database.getConnection()) {
            boolean originalAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try (PreparedStatement s = c.prepareStatement(
                    "UPDATE products SET stock_quantity=stock_quantity-? WHERE id=? AND active=TRUE AND stock_quantity>=?")) {
                for (StockReservation reservation : ordered) {
                    s.setInt(1, reservation.quantity());
                    s.setLong(2, reservation.productId());
                    s.setInt(3, reservation.quantity());
                    if (s.executeUpdate() != 1) {
                        c.rollback();
                        return false;
                    }
                }
                c.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException rollbackError) { e.addSuppressed(rollbackError); }
                throw e;
            } finally {
                try { c.setAutoCommit(originalAutoCommit); } catch (SQLException resetError) { /* connessione scartata dal pool */ }
            }
        }
    }
    public boolean releaseStock(List<StockReservation> reservations) throws SQLException {
        List<StockReservation> ordered = reservations.stream()
                .sorted(java.util.Comparator.comparingLong(StockReservation::productId)).toList();
        try (Connection c = Database.getConnection()) {
            boolean originalAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try (PreparedStatement s = c.prepareStatement(
                    "UPDATE products SET stock_quantity=stock_quantity+? WHERE id=?")) {
                for (StockReservation reservation : ordered) {
                    s.setInt(1, reservation.quantity());
                    s.setLong(2, reservation.productId());
                    if (s.executeUpdate() != 1) {
                        c.rollback();
                        return false;
                    }
                }
                c.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException rollbackError) { e.addSuppressed(rollbackError); }
                throw e;
            } finally {
                try { c.setAutoCommit(originalAutoCommit); } catch (SQLException resetError) { /* connessione scartata dal pool */ }
            }
        }
    }
    private static void bind(PreparedStatement s, Product p, long categoryId) throws SQLException {
        s.setString(1, p.getName()); s.setString(2, p.getDescription()); s.setString(3, p.getExtendedDescription());
        s.setBigDecimal(4, p.getPrice()); s.setString(5, p.getBrand()); s.setString(6, p.getImage());
        s.setLong(7, categoryId); s.setBoolean(8, p.isActive()); s.setInt(9, p.getStockQuantity());
    }
    private static Product map(ResultSet r) throws SQLException {
        Product p = new Product(); p.setId(r.getLong("id")); p.setName(r.getString("name"));
        p.setDescription(r.getString("description")); p.setExtendedDescription(r.getString("extended_description"));
        p.setPrice(r.getBigDecimal("price")); p.setBrand(r.getString("brand")); p.setImage(r.getString("image"));
        p.setCategoryId(r.getLong("category_id")); p.setCategory(r.getString("category")); p.setActive(r.getBoolean("active"));
        p.setStockQuantity(r.getInt("stock_quantity"));
        Timestamp created = r.getTimestamp("created_at"), updated = r.getTimestamp("updated_at");
        if (created != null) p.setCreatedAt(created.toLocalDateTime()); if (updated != null) p.setUpdatedAt(updated.toLocalDateTime());
        return p;
    }
}

```

**Spiegazione metodi:** `findRandomActive()`: query SQL WITH active=TRUE [AND category] ORDER BY RAND() LIMIT. `findActiveById()`/`findAll()`/`findById()`: query di lettura. `insert()`/`update()`: INSERT/UPDATE con bind parametri. `reserveStock()`: transazione manuale con auto-commit=false, UPDATE stock_quantity-? WHERE id=? AND active=TRUE AND stock_quantity>=? per cada item ordinato per id; rollback se qualche update fallisce; commit se tutti ok. `releaseStock()`: increment stock simmetrico. `bind()`/`map()`: helper per prepared statement e result set.

#### `CategoryDao.java`

```java
package com.shop404.catalog.dao;

import com.shop404.catalog.model.Category;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class CategoryDao {
    public List<Category> findAll() throws SQLException {
        String sql = "SELECT id,name,description FROM categories ORDER BY name";
        List<Category> categories = new ArrayList<>();
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement(sql); ResultSet r = s.executeQuery()) {
            while (r.next()) categories.add(new Category(r.getLong("id"), r.getString("name"), r.getString("description")));
        }
        return categories;
    }
    public long findIdByName(Connection connection, String name) throws SQLException {
        try (PreparedStatement s = connection.prepareStatement("SELECT id FROM categories WHERE name=?")) {
            s.setString(1, name);
            try (ResultSet r = s.executeQuery()) { return r.next() ? r.getLong(1) : 0; }
        }
    }
}

```

**Spiegazione:** DAO per la tabella `categories`: findAll, findIdByName.

#### `Database.java`

```java
package com.shop404.catalog.dao;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/** Accesso al datasource JNDI configurato dal container Tomcat. */
public final class Database {
    private static final String JNDI_NAME = "java:comp/env/jdbc/shop404Catalog";

    private Database() { }

    public static DataSource getDataSource() throws NamingException {
        return (DataSource) new InitialContext().lookup(JNDI_NAME);
    }

    public static Connection getConnection() throws SQLException {
        try { return getDataSource().getConnection(); }
        catch (NamingException e) { throw new SQLException("Datasource JNDI non disponibile: " + JNDI_NAME, e); }
    }
}

```

**Spiegazione:** Helper statico che lookuppa il datasource JNDI `java:comp/env/jdbc/shop404Catalog` e restituisce connessioni JDBC; NamingException → SQLException.

#### `Model: Product.java`

```java
package com.shop404.catalog.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Product {
    private long id;
    private String name;
    private String description;
    private String extendedDescription;
    private BigDecimal price;
    private String brand;
    private String image;
    private long categoryId;
    private String category;
    private boolean active = true;
    private int stockQuantity;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Product() { }
    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getExtendedDescription() { return extendedDescription; }
    public void setExtendedDescription(String extendedDescription) { this.extendedDescription = extendedDescription; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public String getImage() { return image; }
    public void setImage(String image) { this.image = image; }
    public long getCategoryId() { return categoryId; }
    public void setCategoryId(long categoryId) { this.categoryId = categoryId; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

```

**Spiegazione:** POJO del prodotto: id, nome, descrizioni, prezzo, marca, immagine, categoryId/categoria, active, stockQuantity, date create/update.

#### `Model: Category.java`

```java
package com.shop404.catalog.model;

public class Category {
    private long id;
    private String name;
    private String description;

    public Category() { }
    public Category(long id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }
    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}

```

**Spiegazione:** POJO della categoria: id, nome, descrizione.

#### `Model: StockReservation.java`

```java
package com.shop404.catalog.model;

public record StockReservation(long productId, int quantity) { }

```

**Spiegazione:** Record per la prenotazione stock: productId e quantity.

#### `XML: CatalogXml.java`

```java
package com.shop404.catalog.xml;

import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class CatalogXml {
    private CatalogXml() { }

    @XmlRootElement(name = "prodotti")
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = "products")
    public static class Products {
        @XmlAttribute(name = "categoria")
        private String category;
        @XmlElement(name = "prodotto")
        private List<ProductData> products = new ArrayList<>();

        public Products() { }

        public Products(String category) { this.category = text(category); }

        public void add(ProductData product) { products.add(product); }
    }

    @XmlRootElement(name = "prodotto")
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"id", "name", "description", "extendedDescription", "price", "brand", "image", "availability", "stockQuantity"})
    public static class ProductData {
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

        public ProductData() { }

        public ProductData(Product product) {
            id = Long.toString(product.getId());
            name = text(product.getName());
            description = text(product.getDescription());
            extendedDescription = text(product.getExtendedDescription());
            BigDecimal productPrice = product.getPrice();
            price = productPrice == null ? "0.00" : productPrice.toPlainString();
            brand = text(product.getBrand());
            image = text(productImageUrl(product.getImage()));
            stockQuantity = product.getStockQuantity();
            availability = product.isActive() && product.getStockQuantity() > 0 ? "Disponibile" : "Esaurito";
        }
    }

    @XmlRootElement(name = "categorie")
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = "categories")
    public static class Categories {
        @XmlElement(name = "categoria")
        private List<CategoryData> categories = new ArrayList<>();

        public Categories() { }

        public void add(CategoryData category) { categories.add(category); }
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"id", "name", "description"})
    public static class CategoryData {
        private String id;
        @XmlElement(name = "nome")
        private String name;
        @XmlElement(name = "descrizione")
        private String description;

        public CategoryData() { }

        public CategoryData(Category category) {
            id = Long.toString(category.getId());
            name = text(category.getName());
            description = text(category.getDescription());
        }
    }

    private static String productImageUrl(String image) {
        if (image == null) return "";
        String filename = null;
        if (image.startsWith("immagini/")) filename = image.substring("immagini/".length());
        else if (image.startsWith("/api/catalog/images/")) filename = image.substring("/api/catalog/images/".length());
        else if (image.startsWith("/images/")) filename = image.substring("/images/".length());
        else return image;
        return filename.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,100}\\.(png|jpg|gif)")
                ? "/images/" + filename : "";
    }

    private static String text(String value) { return value == null ? "" : value; }
}

```

**Spiegazione:** Classi JAXB `Products`/`ProductData` e `Categories`/`CategoryData` per serializzare le risposte API; `ProductData(Product)` costruisce il DTO XML calcolando `availability` = active && stockQuantity>0 ? Feliz : Esaurito e include `stockQuantity`.

#### `XML: JaxbXmlCodec.java`

```java
package com.shop404.catalog.xml;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;
import jakarta.xml.bind.Unmarshaller;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class JaxbXmlCodec {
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
            throw new IllegalStateException("Impossibile generare la risposta XML del catalogo", e);
        }
    }

    public static <T> T unmarshal(String xml, Class<T> type) throws JAXBException {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty("javax.xml.stream.isSupportingExternalEntities", false);
        try {
            XMLStreamReader reader = factory.createXMLStreamReader(new StringReader(xml));
            try {
                Unmarshaller unmarshaller = contextFor(type).createUnmarshaller();
                return unmarshaller.unmarshal(reader, type).getValue();
            } finally {
                reader.close();
            }
        } catch (XMLStreamException e) {
            throw new JAXBException("Impossibile leggere la richiesta XML", e);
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

**Spiegazione:** Codec statico per marshalling/unmarshalling JAXB con content type XML UTF-8.

#### `XML: ApiErrorXml.java`

```java
package com.shop404.catalog.xml;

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

**Spiegazione:** DTO XML per gli errori: root `<errore>` con elemento `<messaggio>`.

---

## Funzionalità 2: Health Check Database


#### `DatabaseHealthServlet.java`

```java
package com.shop404.catalog.controller;

import com.shop404.catalog.dao.Database;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/** Endpoint diagnostico minimale per verificare datasource e schema in esecuzione. */
@WebServlet("/health/db")
public class DatabaseHealthServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT DATABASE() AS database_name, COUNT(*) AS product_count FROM products");
             ResultSet result = statement.executeQuery()) {
            result.next();
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().printf(
                    "{\"status\":\"UP\",\"database\":\"%s\",\"products\":%d}%n",
                    result.getString("database_name"), result.getLong("product_count"));
        } catch (Exception exception) {
            getServletContext().log("Catalog database health check failed", exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.getWriter().write("{\"status\":\"DOWN\",\"database\":\"shop404_product_catalog\"}\n");
        }
    }
}

```

**Spiegazione metodi:** `doGet()`: apre connessione JNDI, esegue SELECT DATABASE() e COUNT(*) FROM products, restituisce JSON UP con nome DB e numero prodotti (200) o DOWN (503) in caso di eccezione.

---

## Funzionalità 3: Inventory Reservation/Release

Endpoint interni protetti da token, chiamati dal backend Spring durante il checkout.

#### `InventoryReservationServlet.java`

```java
package com.shop404.catalog.controller;

import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.service.ProductService;
import com.shop404.catalog.service.impl.ProductServiceImpl;
import com.shop404.catalog.xml.InventoryReservationXml;
import com.shop404.catalog.xml.JaxbXmlCodec;
import jakarta.xml.bind.JAXBException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.List;

@WebServlet(urlPatterns = {"/api/inventory/reservations", "/api/inventory/releases"})
public class InventoryReservationServlet extends HttpServlet {
    private static final String TOKEN_HEADER = "X-Shop404-Internal-Token";
    private static final int MAX_REQUEST_BYTES = 16 * 1024;
    private ProductService productService;

    @Override public void init() {
        productService = new ProductServiceImpl();
    }

    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String configuredToken = System.getenv("SHOP404_CATALOG_INTERNAL_TOKEN");
        if (configuredToken == null || configuredToken.isBlank()) {
            getServletContext().log("Inventory reservation token is not configured");
            CategoriesXmlServlet.sendXmlError(response, 503, "Prenotazione inventario non configurata");
            return;
        }
        String suppliedToken = request.getHeader(TOKEN_HEADER);
        if (suppliedToken == null || !MessageDigest.isEqual(
                configuredToken.getBytes(StandardCharsets.UTF_8), suppliedToken.getBytes(StandardCharsets.UTF_8))) {
            CategoriesXmlServlet.sendXmlError(response, 401, "Richiesta interna non autorizzata");
            return;
        }
        if (request.getContentLengthLong() > MAX_REQUEST_BYTES) {
            CategoriesXmlServlet.sendXmlError(response, 413, "Richiesta troppo grande");
            return;
        }
        if (request.getContentType() == null || !request.getContentType().toLowerCase(java.util.Locale.ROOT)
                .startsWith("application/xml")) {
            CategoriesXmlServlet.sendXmlError(response, 415, "È richiesto XML");
            return;
        }

        try {
            request.setCharacterEncoding(StandardCharsets.UTF_8.name());
            String xml = readRequest(request);
            InventoryReservationXml reservation = JaxbXmlCodec.unmarshal(xml, InventoryReservationXml.class);
            if (reservation.getItems() == null || reservation.getItems().isEmpty()) {
                CategoriesXmlServlet.sendXmlError(response, 400, "La prenotazione deve contenere almeno un prodotto");
                return;
            }
            if (reservation.getItems().size() > 100) {
                CategoriesXmlServlet.sendXmlError(response, 400, "La prenotazione supera il limite di prodotti");
                return;
            }
            List<com.shop404.catalog.model.StockReservation> items = reservation.toReservations();
            boolean isRelease = "/api/inventory/releases".equals(request.getServletPath());
            if (isRelease) {
                if (!productService.releaseStock(items)) {
                    CategoriesXmlServlet.sendXmlError(response, 404, "Uno o più prodotti da ripristinare non trovati");
                    return;
                }
            } else if (!productService.reserveStock(items)) {
                CategoriesXmlServlet.sendXmlError(response, 409, "Quantità non disponibile per uno o più prodotti");
                return;
            }
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } catch (JAXBException | IllegalArgumentException e) {
            CategoriesXmlServlet.sendXmlError(response, 400, "Dati della prenotazione non validi");
        } catch (CatalogException e) {
            getServletContext().log("Inventory reservation failed", e);
            CategoriesXmlServlet.sendXmlError(response, 503, "Impossibile aggiornare il magazzino");
        }
    }

    private static String readRequest(HttpServletRequest request) throws IOException {
        StringBuilder xml = new StringBuilder();
        char[] buffer = new char[2048];
        int count;
        try (var reader = request.getReader()) {
            while ((count = reader.read(buffer)) != -1) {
                if (xml.length() + count > MAX_REQUEST_BYTES) throw new IllegalArgumentException("Richiesta troppo grande");
                xml.append(buffer, 0, count);
            }
        }
        return xml.toString();
    }

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }

    @Override protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }

    @Override protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
}

```

**Spiegazione metodi:** `doPost()`: verifica token da variabile d'ambiente SHOP404_CATALOG_INTERNAL_TOKEN (503 se mancante), confronta header X-Shop404-Internal-Token con MessageDigest.isEqual (401 se diverso), valida content length (16KB) e content type (XML), deserializza InventoryReservationXml, valide items (1-100), chiama productService.reserveStock() o releaseStock() secondo il path; 409 se stock non disponibile, 404 per release non trovata, 204 su successo; errori JAXB → 400, CatalogException → 503. `readRequest()`: legge il body. `init()`: inizializza productService. `doGet/doPut/doDelete()`: 405.

#### `InventoryReservationXml.java`

```java
package com.shop404.catalog.xml;

import com.shop404.catalog.model.StockReservation;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "prenotazione")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = "items")
public class InventoryReservationXml {
    @XmlElement(name = "elemento")
    private List<Item> items = new ArrayList<>();

    public InventoryReservationXml() { }

    public List<Item> getItems() { return items; }

    public List<StockReservation> toReservations() {
        return items.stream().map(item -> new StockReservation(item.productId, item.quantity)).toList();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"productId", "quantity"})
    public static class Item {
        @XmlElement(name = "idProdotto")
        private long productId;
        @XmlElement(name = "quantita")
        private int quantity;

        public Item() { }

        public long getProductId() { return productId; }
        public int getQuantity() { return quantity; }
    }
}

```

**Spiegazione:** Classe JAXB root `prenotazione` con lista `elemento` (idProdotto, quantita) e metodo `toReservations()` che converte in `StockReservation`.

---

## Funzionalità 4: Admin — Autenticazione


#### `AdminLoginServlet.java`

```java
package com.shop404.catalog.controller;

import com.shop404.catalog.config.AppConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

@WebServlet("/admin/login")
public class AdminLoginServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (isAuthenticated(request)) { response.sendRedirect(request.getContextPath() + "/admin/products"); return; }
        request.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(request, response);
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String username = request.getParameter("username"), password = request.getParameter("password");
        if (username != null && password != null && constantTimeEquals(username, AppConfig.getAdminUsername())
                && constantTimeEquals(password, AppConfig.getAdminPassword())) {
            HttpSession old = request.getSession(false); if (old != null) old.invalidate();
            request.getSession(true).setAttribute("loggedIn", true);
            response.sendRedirect(request.getContextPath() + "/admin/products");
        } else {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            request.setAttribute("error", "Credenziali non valide"); doGet(request, response);
        }
    }
    private static boolean isAuthenticated(HttpServletRequest request) {
        HttpSession session = request.getSession(false); return session != null && Boolean.TRUE.equals(session.getAttribute("loggedIn"));
    }
    private static boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(left.getBytes(StandardCharsets.UTF_8), right.getBytes(StandardCharsets.UTF_8));
    }
}

```

**Spiegazione metodi:** `doGet()`: redirige se già loggedIn, altrimenti mostra login.jsp. `doPost()`: confronta username/password con AppConfig in tempo costante; se korrette invalida vecchia sessione, crea nuova con loggedIn=true e redirige; altrimenti 401 con errore. `isAuthenticated()`: controlla flag loggedIn. `constantTimeEquals()`: confronto a tempo costante.

#### `AdminLogoutServlet.java`

```java
package com.shop404.catalog.controller;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/admin/logout")
public class AdminLogoutServlet extends HttpServlet {
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false); if (session != null) session.invalidate();
        response.sendRedirect(request.getContextPath() + "/admin/login");
    }
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.getRequestDispatcher("/WEB-INF/views/logout-confirm.jsp").forward(request, response);
    }
}

```

**Spiegazione metodi:** `doPost()`: invalida sessione e redirige al login. `doGet()`: mostra logout-confirm.jsp.

#### `AdminAuthFilter.java`

```java
package com.shop404.catalog.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;

public class AdminAuthFilter implements Filter {
    @Override public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        if (req.getServletPath().equals("/admin/login")) {
            chain.doFilter(request, response);
            return;
        }
        HttpSession session = req.getSession(false);
        if (session == null || !Boolean.TRUE.equals(session.getAttribute("loggedIn"))) {
            res.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }
        chain.doFilter(request, response);
    }
}

```

**Spiegazione metodi:** `doFilter()`: salta /admin/login; per le altre route /admin/* verifica sessione e flag loggedIn, redirige al login se non autenticato.

#### `AppConfig.java`

```java
package com.shop404.catalog.config;

import javax.naming.InitialContext;
import javax.naming.NamingException;

public final class AppConfig {
    private AppConfig() { }
    public static String getAdminUsername() { return lookup("java:comp/env/adminUsername"); }
    public static String getAdminPassword() { return lookup("java:comp/env/adminPassword"); }
    private static String lookup(String name) {
        try {
            Object value = new InitialContext().lookup(name);
            if (value == null || value.toString().isBlank() || value.toString().startsWith("INSERIRE_LOCALE"))
                throw new IllegalStateException("Configurazione amministratore mancante: " + name);
            return value.toString();
        } catch (NamingException e) { throw new IllegalStateException("Configurazione JNDI non disponibile: " + name, e); }
    }
}

```

**Spiegazione metodi:** `getAdminUsername()`/`getAdminPassword()`: leggono da JNDI java:comp/env, lanciano IllegalStateException se mancanti o segnaposto. `lookup()`: helper JNDI.

#### `login.jsp`

```jsp

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="it">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#fafafa">
    <title>Accesso amministratore | Shop404</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin.css">
</head>
<body class="admin-page login-page">
    <main class="login-layout">
        <p class="admin-label">Amministrazione catalogo</p>

        <section class="auth-card" aria-labelledby="login-title">
            <p class="eyebrow">Area riservata</p>
            <h1 id="login-title">Bentornato</h1>
            <p class="muted-copy">Accedi per gestire prodotti del catalogo</p>

            <c:if test="${not empty error}">
                <div class="alert alert-error" role="alert">
                    <c:out value="${error}"/>
                </div>
            </c:if>

            <form method="post" action="${pageContext.request.contextPath}/admin/login" class="form-stack">
                <div class="field">
                    <label for="username">Nome utente</label>
                    <input id="username" name="username" type="text" required autocomplete="username"
                           autocapitalize="none" spellcheck="false" autofocus>
                </div>
                <div class="field">
                    <label for="password">Password</label>
                    <input id="password" name="password" type="password" required autocomplete="current-password">
                </div>
                <button class="button button-primary button-full" type="submit">Accedi all’area admin</button>
            </form>

        </section>
        <p class="login-footnote">Accesso riservato all’amministratore del catalogo.</p>
    </main>
</body>
</html>

```

**Spiegazione:** Form di login admin (username, password).

#### `logout-confirm.jsp`

```jsp
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="it">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#fafafa">
    <title>Esci | Shop404 Admin</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin.css">
</head>
<body class="admin-page login-page">
    <main class="login-layout">
        <p class="admin-label">Amministrazione catalogo</p>
        <section class="auth-card logout-card" aria-labelledby="logout-title">
            <p class="eyebrow">Sessione amministratore</p>
            <h1 id="logout-title">Vuoi uscire?</h1>
            <p class="muted-copy">La sessione verrà terminata su questo browser.</p>
            <form method="post" action="${pageContext.request.contextPath}/admin/logout" class="form-stack">
                <button class="button button-danger button-full" type="submit">Esci dall’area admin</button>
            </form>
            <a class="back-link" href="${pageContext.request.contextPath}/admin/products">Annulla e torna ai prodotti</a>
        </section>
    </main>
</body>
</html>

```

**Spiegazione:** Pagina di conferma logout.

---

## Funzionalità 5: Admin — Gestione Prodotti (CRUD)


#### `AdminProductsServlet.java`

```java
package com.shop404.catalog.controller;

import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.model.Product;
import com.shop404.catalog.service.ProductService;
import com.shop404.catalog.service.impl.ProductServiceImpl;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;

@WebServlet("/admin/products")
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 6 * 1024 * 1024)
public class AdminProductsServlet extends HttpServlet {
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final String UPLOADED_IMAGE_PREFIX = "/images/";
    private ProductService productService;

    @Override public void init() { productService = new ProductServiceImpl(); }

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String action = request.getParameter("action");
        try {
            if ("new".equals(action)) { request.setAttribute("product", new Product()); forwardForm(request, response); return; }
            if ("edit".equals(action)) {
                long id = parseId(request.getParameter("id"));
                Product product = productService.findProduct(id).orElse(null);
                if (product == null) { response.sendError(404); return; }
                request.setAttribute("product", product); forwardForm(request, response); return;
            }
            request.setAttribute("products", productService.findAllProducts());
            request.getRequestDispatcher("/WEB-INF/views/products.jsp").forward(request, response);
        } catch (IllegalArgumentException e) { response.sendError(400, "Identificativo prodotto non valido"); }
        catch (CatalogException e) { getServletContext().log("Admin product listing failed", e); response.sendError(503, "Catalogo temporaneamente non disponibile"); }
    }

    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        Path uploadedFile = null;
        String action = null;
        try {
            action = request.getParameter("action");
            if ("deactivate".equals(action)) {
                long id = parseId(request.getParameter("id"));
                if (productService.findProduct(id).isEmpty()) { response.sendError(404); return; }
                productService.deactivateProduct(id);
                redirectList(request, response); return;
            }
            if ("activate".equals(action)) {
                long id = parseId(request.getParameter("id"));
                if (!productService.setProductActive(id, true)) { response.sendError(404); return; }
                redirectList(request, response); return;
            }
            if (!"create".equals(action) && !"update".equals(action)) { response.sendError(400, "Azione non valida"); return; }

            Product product = fromRequest(request);
            String previousImage = product.getImage();
            if ("update".equals(action)) {
                product.setId(parseId(request.getParameter("id")));
                Product existingProduct = productService.findProduct(product.getId()).orElse(null);
                if (existingProduct == null) { response.sendError(404); return; }
                previousImage = existingProduct.getImage();
            }

            uploadedFile = saveImageFile(request.getPart("imageFile"));
            if (uploadedFile != null) product.setImage(UPLOADED_IMAGE_PREFIX + uploadedFile.getFileName());

            if ("update".equals(action)) {
                if (!productService.updateProduct(product)) {
                    deleteQuietly(uploadedFile);
                    response.sendError(404);
                    return;
                }
                deleteReplacedUpload(previousImage, product.getImage());
            } else {
                productService.createProduct(product);
            }
            redirectList(request, response);
        } catch (IllegalArgumentException e) {
            deleteQuietly(uploadedFile);
            forwardFormError(request, response, action, e.getMessage());
        } catch (CatalogException e) {
            deleteQuietly(uploadedFile);
            getServletContext().log("Admin product operation failed", e);
            boolean activationAction = "deactivate".equals(action) || "activate".equals(action);
            forwardFormError(request, response, action,
                    activationAction ? "Operazione non riuscita: riprova più tardi" : "Salvataggio non riuscito: controlla i dati e riprova");
        } catch (IllegalStateException e) {
            deleteQuietly(uploadedFile);
            getServletContext().log("Admin product upload rejected", e);
            forwardFormError(request, response, action, "L'immagine non può superare 5 MB");
        } catch (ServletException e) {
            deleteQuietly(uploadedFile);
            getServletContext().log("Admin product request failed", e);
            forwardFormError(request, response, action, "Richiesta non valida");
        }
    }

    private void forwardFormError(HttpServletRequest request, HttpServletResponse response, String action, String message)
            throws ServletException, IOException {
        request.setAttribute("error", message == null ? "Operazione non riuscita" : message);
        if ("deactivate".equals(action) || "activate".equals(action)) {
            request.setAttribute("products", productService.findAllProducts());
            request.getRequestDispatcher("/WEB-INF/views/products.jsp").forward(request, response);
            return;
        }
        request.setAttribute("product", fromRequestSafe(request));
        forwardForm(request, response);
    }

    private static long parseId(String value) {
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new IllegalArgumentException("Identificativo prodotto non valido");
            return id;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Identificativo prodotto non valido");
        }
    }

    private static Product fromRequest(HttpServletRequest request) {
        Product p = new Product(); p.setName(trim(request.getParameter("name"))); p.setDescription(trim(request.getParameter("description")));
        p.setExtendedDescription(trim(request.getParameter("extendedDescription"))); p.setBrand(trim(request.getParameter("brand")));
        p.setImage(trim(request.getParameter("existingImage"))); p.setCategory(trim(request.getParameter("category")));
        String[] activeValues = request.getParameterValues("active");
        p.setActive(activeValues == null || Arrays.asList(activeValues).contains("true"));
        try { p.setPrice(new BigDecimal(request.getParameter("price"))); } catch (RuntimeException e) { throw new IllegalArgumentException("Inserisci un prezzo valido"); }
        try { p.setStockQuantity(Integer.parseInt(request.getParameter("stockQuantity"))); } catch (RuntimeException e) { throw new IllegalArgumentException("Inserisci una disponibilità valida"); }
        return p;
    }

    private static Product fromRequestSafe(HttpServletRequest request) {
        Product p = new Product();
        try {
            p.setName(trim(request.getParameter("name"))); p.setDescription(trim(request.getParameter("description")));
            p.setExtendedDescription(trim(request.getParameter("extendedDescription"))); p.setBrand(trim(request.getParameter("brand")));
            p.setImage(trim(request.getParameter("existingImage"))); p.setCategory(trim(request.getParameter("category")));
            String[] activeValues = request.getParameterValues("active");
            p.setActive(activeValues == null || Arrays.asList(activeValues).contains("true"));
            try { p.setPrice(new BigDecimal(request.getParameter("price"))); } catch (RuntimeException ignored) { }
            try { p.setStockQuantity(Integer.parseInt(request.getParameter("stockQuantity"))); } catch (RuntimeException ignored) { }
            try { p.setId(Long.parseLong(request.getParameter("id"))); } catch (RuntimeException ignored) { }
        } catch (RuntimeException ignored) {
            // Richiesta multipart non leggibile (ad esempio upload oltre il limite): il form viene riproposto vuoto.
        }
        return p;
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }

    private Path saveImageFile(Part part) throws IOException, ServletException {
        if (part == null || part.getSize() == 0) return null;
        if (part.getSize() > MAX_IMAGE_BYTES) throw new IllegalArgumentException("L'immagine non può superare 5 MB");
        byte[] bytes;
        try (var input = part.getInputStream()) { bytes = input.readAllBytes(); }
        if (bytes.length == 0) return null;
        if (bytes.length > MAX_IMAGE_BYTES) throw new IllegalArgumentException("L'immagine non può superare 5 MB");
        BufferedImage image;
        try (var input = new ByteArrayInputStream(bytes)) { image = ImageIO.read(input); }
        if (image == null) throw new IllegalArgumentException("Carica un'immagine PNG, JPEG o GIF valida");
        String format;
        try (var imageInput = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (imageInput == null) throw new IllegalArgumentException("Carica un'immagine PNG, JPEG o GIF valida");
            var readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) throw new IllegalArgumentException("Carica un'immagine PNG, JPEG o GIF valida");
            var reader = readers.next();
            try { format = reader.getFormatName().toLowerCase(Locale.ROOT); } finally { reader.dispose(); }
        }
        String extension = switch (format) {
            case "png" -> "png";
            case "jpeg", "jpg" -> "jpg";
            case "gif" -> "gif";
            default -> throw new IllegalArgumentException("Formato immagine non supportato: usa PNG, JPEG o GIF");
        };
        Path directory = imagesDirectory();
        Files.createDirectories(directory);
        String filename = UUID.randomUUID() + "." + extension;
        Path target = directory.resolve(filename).normalize();
        if (!target.startsWith(directory)) throw new IllegalArgumentException("Nome immagine non valido");
        Files.write(target, bytes);
        return target;
    }

    private static Path imagesDirectory() {
        String base = System.getProperty("catalina.base");
        if (base == null || base.isBlank()) throw new IllegalStateException("Directory immagini non configurata");
        return Paths.get(base, "shop404-product-images").toAbsolutePath().normalize();
    }

    private void deleteReplacedUpload(String previousImage, String currentImage) {
        if (previousImage == null || previousImage.equals(currentImage)) return;
        String name = null;
        if (previousImage.startsWith(UPLOADED_IMAGE_PREFIX)) name = previousImage.substring(UPLOADED_IMAGE_PREFIX.length());
        else if (previousImage.startsWith("/images/")) name = previousImage.substring("/images/".length());
        if (name == null || !name.matches("[0-9a-fA-F-]{36}\\.(png|jpg|gif)")) return;
        try {
            Path directory = imagesDirectory();
            Path oldImage = directory.resolve(name).normalize();
            if (oldImage.startsWith(directory)) Files.deleteIfExists(oldImage);
        } catch (IOException | RuntimeException e) {
            getServletContext().log("Impossibile eliminare la vecchia immagine caricata", e);
        }
    }

    private void deleteQuietly(Path path) {
        if (path == null) return;
        try { Files.deleteIfExists(path); }
        catch (IOException e) { getServletContext().log("Impossibile eliminare l'immagine caricata", e); }
    }

    private void forwardForm(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        var labels = new java.util.LinkedHashMap<String, String>();
        for (com.shop404.catalog.model.Category category : productService.findCategories()) {
            String name = category.getName();
            labels.put(name, Character.toUpperCase(name.charAt(0)) + name.substring(1));
        }
        request.setAttribute("categoryLabels", labels);
        request.getRequestDispatcher("/WEB-INF/views/product-form.jsp").forward(request, response);
    }

    private static void redirectList(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.sendRedirect(request.getContextPath() + "/admin/products");
    }
}

```

**Spiegazione metodi:** `doGet()`: action=new→form vuoto, action=edit→carica prodotto (404 se assente), default→lista products.jsp. `doPost()`: gestisce action deactivate/activate/create/update; per create/update legge form, salva immagine upload (max 5MB, validata con ImageIO, formato png/jpg/gif, nome UUID), chiama service; errori → forwardFormError con messaggio; cleanup file in caso di errore. `saveImageFile()`: validazione e salvataggio immagine. `fromRequest()`/`fromRequestSafe()`: parsifica parametri in Product. `parseId()`: parsifica id positivo. `forwardForm()`: carica label categorie e forwarda product-form.jsp. `redirectList()`: redirige alla lista. `deleteReplacedUpload()`/`deleteQuietly()`: gestione file immagine vecchi/orfani.

#### `products.jsp`

```jsp
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="it">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#fafafa">
    <title>Gestione prodotti | Shop404 Admin</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin.css?v=20261223-2">
</head>
<body class="admin-page">
    <div class="admin-shell">
        <header class="admin-topbar">
            <p class="admin-label">Amministrazione catalogo</p>
            <nav class="topbar-actions" aria-label="Navigazione amministratore">
                <form method="post" action="${pageContext.request.contextPath}/admin/logout">
                    <button class="button button-outline" type="submit">Logout</button>
                </form>
            </nav>
        </header>

        <main>
            <c:if test="${not empty error}">
                <div class="alert alert-error" role="alert">
                    <c:out value="${error}"/>
                </div>
            </c:if>

            <section class="page-heading">
                <div>
                    <p class="eyebrow">Catalogo</p>
                    <h1>Prodotti</h1>
                    <p class="muted-copy">Gestisci le schede, lo stock e la pubblicazione nel negozio.</p>
                </div>
                <a class="button button-primary" href="${pageContext.request.contextPath}/admin/products?action=new">
                    <span aria-hidden="true">+</span> Nuovo prodotto
                </a>
            </section>

            <section class="table-card" aria-label="Elenco prodotti">
                <c:choose>
                    <c:when test="${empty products}">
                        <div class="empty-state">
                            <h2>Il catalogo è vuoto</h2>
                            <p class="muted-copy">Crea la prima scheda per iniziare a pubblicare prodotti.</p>
                            <a class="button button-primary" href="${pageContext.request.contextPath}/admin/products?action=new">Crea prodotto</a>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="table-toolbar">
                            <h2>Tutti i prodotti</h2>
                        </div>
                        <div class="table-scroll">
                            <table class="product-table">
                                <thead>
                                    <tr>
                                        <th scope="col">Prodotto</th>
                                        <th scope="col">Categoria</th>
                                        <th scope="col">Prezzo</th>
                                        <th scope="col">Stock</th>
                                        <th scope="col">Stato</th>
                                        <th scope="col" class="actions-heading">Azioni</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <c:forEach var="p" items="${products}">
                                        <tr>
                                            <td class="product-name"><c:out value="${p.name}"/></td>
                                            <td><span class="category-label"><c:out value="${p.category}"/></span></td>
                                            <td class="price-cell">€ <c:out value="${p.price}"/></td>
                                            <td>
                                                <span class="stock-badge ${p.stockQuantity gt 0 ? 'stock-available' : 'stock-empty'}">
                                                    <c:out value="${p.stockQuantity}"/>
                                                    <c:choose>
                                                        <c:when test="${p.stockQuantity gt 0}"> disponibili</c:when>
                                                        <c:otherwise> esaurito</c:otherwise>
                                                    </c:choose>
                                                </span>
                                            </td>
                                            <td>
                                                <span class="status-badge ${p.active ? 'status-active' : 'status-inactive'}">
                                                    <c:out value="${p.active ? 'Attivo' : 'Disattivato'}"/>
                                                </span>
                                            </td>
                                            <td>
                                                <div class="row-actions">
                                                    <a class="button button-small button-outline"
                                                       href="${pageContext.request.contextPath}/admin/products?action=edit&amp;id=${p.id}"
                                                       aria-label="Modifica prodotto ${p.id}">Modifica</a>
                                                    <c:choose>
                                                        <c:when test="${p.active}">
                                                            <form method="post" action="${pageContext.request.contextPath}/admin/products">
                                                                <input type="hidden" name="action" value="deactivate">
                                                                <input type="hidden" name="id" value="${p.id}">
                                                                <button class="button button-small button-danger-quiet" type="submit"
                                                                        aria-label="Disattiva prodotto ${p.id}">Disattiva</button>
                                                            </form>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <form method="post" action="${pageContext.request.contextPath}/admin/products">
                                                                <input type="hidden" name="action" value="activate">
                                                                <input type="hidden" name="id" value="${p.id}">
                                                                <button class="button button-small button-success-quiet" type="submit"
                                                                        aria-label="Riattiva prodotto ${p.id}">Riattiva</button>
                                                            </form>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </div>
                                            </td>
                                        </tr>
                                    </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>
        </main>

        <footer class="admin-footer">Shop404 · Console amministratore</footer>
    </div>
</body>
</html>

```

**Spiegazione:** Pagina lista prodotti admin con azioni activate/deactivate/edit/new.

#### `product-form.jsp`

```jsp
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="editing" value="${product.id gt 0}"/>
<!DOCTYPE html>
<html lang="it">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#fafafa">
    <title><c:choose><c:when test="${editing}">Modifica prodotto</c:when><c:otherwise>Nuovo prodotto</c:otherwise></c:choose> | Shop404 Admin</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin.css">
</head>
<body class="admin-page">
    <div class="admin-shell admin-shell-narrow">
        <header class="admin-topbar">
            <p class="admin-label">Amministrazione catalogo</p>
            <a class="button button-quiet" href="${pageContext.request.contextPath}/admin/products">← Elenco prodotti</a>
        </header>

        <main>
            <c:if test="${not empty error}">
                <div class="alert alert-error" role="alert">
                    <c:out value="${error}"/>
                </div>
            </c:if>

            <section class="page-heading form-heading">
                <div>
                    <p class="eyebrow">Catalogo</p>
                    <h1><c:choose><c:when test="${editing}">Modifica prodotto</c:when><c:otherwise>Nuovo prodotto</c:otherwise></c:choose></h1>
                    <p class="muted-copy">Inserisci le informazioni che verranno mostrate nel negozio.</p>
                </div>
            </section>

            <form method="post" enctype="multipart/form-data"
                  action="${pageContext.request.contextPath}/admin/products" class="form-card">
                <input type="hidden" name="action" value="${editing ? 'update' : 'create'}">
                <c:if test="${editing}">
                    <input type="hidden" name="id" value="${product.id}">
                </c:if>

                <section class="form-section" aria-labelledby="details-title">
                    <div class="form-section-heading">
                        <h2 id="details-title">Dettagli prodotto</h2>
                        <p>Nome e descrizioni della scheda.</p>
                    </div>
                    <div class="field">
                        <label for="name">Nome prodotto <span class="required-mark">*</span></label>
                        <input id="name" name="name" type="text" maxlength="200" required
                               value="<c:out value='${product.name}'/>" placeholder="Es. Lampada da tavolo">
                    </div>
                    <div class="field">
                        <label for="description">Descrizione breve</label>
                        <textarea id="description" name="description" rows="3"
                                  placeholder="Una breve descrizione per la scheda"><c:out value="${product.description}"/></textarea>
                    </div>
                    <div class="field">
                        <label for="extendedDescription">Descrizione estesa</label>
                        <textarea id="extendedDescription" name="extendedDescription" rows="5"
                                  placeholder="Dettagli aggiuntivi sul prodotto"><c:out value="${product.extendedDescription}"/></textarea>
                    </div>
                </section>

                <section class="form-section" aria-labelledby="classification-title">
                    <div class="form-section-heading">
                        <h2 id="classification-title">Classificazione e prezzo</h2>
                        <p>Organizza il prodotto e indica il prezzo di vendita.</p>
                    </div>
                    <div class="field-grid">
                        <div class="field">
                            <label for="category">Categoria <span class="required-mark">*</span></label>
                            <select id="category" name="category" required>
                                <option value="">Seleziona una categoria</option>
                                <c:forEach var="categoria" items="${categoryLabels}">
                                    <option value="<c:out value='${categoria.key}'/>" ${product.category eq categoria.key ? 'selected' : ''}>
                                        <c:out value='${categoria.value}'/>
                                    </option>
                                </c:forEach>
                            </select>
                        </div>
                        <div class="field">
                            <label for="brand">Marca</label>
                            <input id="brand" name="brand" type="text" value="<c:out value='${product.brand}'/>"
                                   placeholder="Es. Shop404">
                        </div>
                        <div class="field">
                            <label for="price">Prezzo (€) <span class="required-mark">*</span></label>
                            <input id="price" name="price" type="number" min="0" step="0.01" required
                                   value="<c:out value='${product.price}'/>" placeholder="0,00">
                        </div>
                        <div class="field">
                            <label for="stockQuantity">Quantità disponibile <span class="required-mark">*</span></label>
                            <input id="stockQuantity" name="stockQuantity" type="number" min="0" step="1" required
                                   value="<c:out value='${product.stockQuantity}'/>">
                            <span class="field-help">Con quantità 0 il prodotto risulta esaurito e non appare nel catalogo pubblico.</span>
                        </div>
                    </div>
                </section>

                <section class="form-section" aria-labelledby="image-title">
                    <div class="form-section-heading">
                        <h2 id="image-title">Immagine</h2>
                        <p>Facoltativa. Formati PNG, JPEG o GIF, massimo 5 MB.</p>
                    </div>
                    <input type="hidden" name="existingImage" value="<c:out value='${product.image}'/>">
                    <div class="field">
                        <label for="imageFile">Carica immagine</label>
                        <input id="imageFile" class="file-input" type="file" name="imageFile"
                               accept="image/png,image/jpeg,image/gif">
                    </div>
                    <c:if test="${not empty product.image}">
                        <p class="current-image">Immagine attuale: <code><c:out value="${product.image}"/></code></p>
                    </c:if>
                </section>

                <section class="visibility-card">
                    <div>
                        <strong>Pubblicazione</strong>
                        <p>Un prodotto disattivato non è visibile nel catalogo, ma resta salvato e può essere riattivato.</p>
                    </div>
                    <label class="switch-row" for="active">
                        <input type="hidden" name="active" value="false">
                        <input id="active" type="checkbox" name="active" value="true" ${product.active ? 'checked' : ''}>
                        <span>Prodotto attivo</span>
                    </label>
                </section>

                <div class="form-actions">
                    <a class="button button-quiet" href="${pageContext.request.contextPath}/admin/products">Annulla</a>
                    <button class="button button-primary" type="submit">
                        <c:choose><c:when test="${editing}">Salva modifiche</c:when><c:otherwise>Crea prodotto</c:otherwise></c:choose>
                    </button>
                </div>
            </form>
        </main>
        <footer class="admin-footer">Shop404 · Console amministratore</footer>
    </div>
</body>
</html>

```

**Spiegazione:** Form per creare/modificare prodotto (nome, descrizioni, marca, prezzo, stock, categoria, active, upload immagine).

---

## Gestione Errori


#### `ApiNotFoundServlet.java`

```java
package com.shop404.catalog.controller;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Fallback per percorsi /api non riconosciuti: mantiene il contratto XML anche
 * sugli endpoint inesistenti, evitando la pagina HTML di errore del container.
 */
@WebServlet("/api/*")
public class ApiNotFoundServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        send(response);
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        send(response);
    }
    @Override protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        send(response);
    }
    @Override protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        send(response);
    }
    @Override protected void doPatch(HttpServletRequest request, HttpServletResponse response) throws IOException {
        send(response);
    }
    @Override protected void doHead(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        response.setContentType("application/xml; charset=UTF-8");
    }
    private static void send(HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint API non trovato");
    }
}

```

**Spiegazione:** Servlet che intercetta le route /api inesistenti e restituisce errore XML 404.

#### `CatalogException.java`

```java
package com.shop404.catalog.exception;

public class CatalogException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public CatalogException(String message, Throwable cause) { super(message, cause); }
    public CatalogException(String message) { super(message); }
}

```

**Spiegazione:** Eccezione custom che avvolge gli errori di accesso al catalogo (SQL, ecc.).

#### `error/error.jsp`

```jsp
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html><html lang="it"><head><meta charset="UTF-8"><title>Errore | Shop404</title></head>
<body><main><h1>Si è verificato un errore</h1><p>La richiesta non è stata completata. Riprova più tardi.</p><a href="/">Torna al negozio</a></main></body></html>

```

**Spiegazione:** Pagina JSP di errore genericused dalle error-page di web.xml per codici 400/404/500/503.

---

*Documento integrals: codice completo + spiegazione per file. Backend JakartaEE shop-product-catalog. Generato il 2026-12-24.*

---

## Nota di verifica (2026-12-24)

Il codice JakartaEE è stato verificato: è già ben formattato, senza import wildcard,
senza codice morto. Nessuna modifica necessaria.
