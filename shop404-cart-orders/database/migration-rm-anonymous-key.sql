-- Migrazione: rimozione della chiave UUID anonymous_key da carts e orders.
-- Da eseguire sul database esistente shop404_cart_orders prima di avviare la nuova versione.
-- Per installazioni nuove lo schema aggiornato è src/main/resources/schema.sql.

-- 1) orders: aggiunge cart_id e lo popola dal carrello d'origine tramite l'ex UUID
-- (eseguire PRIMA di eliminare anonymous_key da carts)
ALTER TABLE orders ADD COLUMN cart_id BIGINT NULL AFTER user_id;
UPDATE orders o JOIN carts c ON o.anonymous_key = c.anonymous_key SET o.cart_id = c.id;
-- Gli ordini senza carrello corrispondente restano con cart_id NULL:
-- vanno sistemati manualmente prima del passo 3.

-- 2) carts: elimina il vincolo unique e la colonna UUID
ALTER TABLE carts DROP INDEX uk_carts_anonymous_key;
ALTER TABLE carts DROP COLUMN anonymous_key;

-- 3) orders: rende cart_id obbligatorio, elimina UUID e indici vecchi,
-- aggiunge FK e indice su cart_id
-- idx_orders_anonymous_created esiste nel DB locale; se assente, saltare quella riga
ALTER TABLE orders MODIFY COLUMN cart_id BIGINT NOT NULL;
ALTER TABLE orders DROP INDEX idx_orders_anon;
ALTER TABLE orders DROP INDEX idx_orders_anonymous_created;
ALTER TABLE orders DROP COLUMN anonymous_key;
ALTER TABLE orders ADD CONSTRAINT fk_orders_cart FOREIGN KEY (cart_id) REFERENCES carts(id);
ALTER TABLE orders ADD INDEX idx_orders_cart (cart_id);
