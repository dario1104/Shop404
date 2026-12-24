-- Eseguire come amministratore MySQL (ad esempio in Workbench).
-- Sostituire la password segnaposto prima di eseguire.
CREATE DATABASE IF NOT EXISTS shop404_product_catalog
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'shop404_catalog_app'@'localhost'
  IDENTIFIED BY 'SOSTITUIRE_CON_PASSWORD_LOCALE';

GRANT SELECT, INSERT, UPDATE, DELETE
  ON shop404_product_catalog.* TO 'shop404_catalog_app'@'localhost';

FLUSH PRIVILEGES;
