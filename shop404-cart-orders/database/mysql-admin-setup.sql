-- Eseguire come amministratore MySQL (ad esempio da Workbench).
-- Sostituire il valore segnaposto con una password locale distinta.
CREATE DATABASE IF NOT EXISTS shop404_cart_orders
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'shop404_orders_app'@'localhost'
  IDENTIFIED BY 'SOSTITUIRE_CON_PASSWORD_LOCALE';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
  ON shop404_cart_orders.*
  TO 'shop404_orders_app'@'localhost';

FLUSH PRIVILEGES;
