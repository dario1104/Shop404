-- Eseguire UNA SOLA VOLTA sul database shop404_cart_orders esistente,
-- dopo aver effettuato un backup e prima di avviare la nuova versione.
-- Consolida i carrelli attivi dell'utente logico 1 in un solo carrello,
-- preservando e sommando le quantità dei prodotti duplicati.

START TRANSACTION;

INSERT INTO carts (user_id, status)
SELECT 1, 'ACTIVE'
WHERE NOT EXISTS (
    SELECT 1 FROM carts WHERE user_id = 1 AND status = 'ACTIVE'
);

SET @target_cart_id := (
    SELECT MIN(id) FROM carts WHERE user_id = 1 AND status = 'ACTIVE'
);

INSERT INTO cart_items (cart_id, product_id, product_name, unit_price, image, quantity)
SELECT @target_cart_id, ci.product_id, MAX(ci.product_name), MAX(ci.unit_price),
       MAX(ci.image), SUM(ci.quantity)
FROM carts c
JOIN cart_items ci ON ci.cart_id = c.id
WHERE c.user_id = 1
  AND c.status = 'ACTIVE'
  AND c.id <> @target_cart_id
GROUP BY ci.product_id
ON DUPLICATE KEY UPDATE
    quantity = cart_items.quantity + VALUES(quantity),
    product_name = VALUES(product_name),
    unit_price = VALUES(unit_price),
    image = VALUES(image);

DELETE ci
FROM cart_items ci
JOIN carts c ON c.id = ci.cart_id
WHERE c.user_id = 1
  AND c.status = 'ACTIVE'
  AND c.id <> @target_cart_id;

UPDATE carts
SET status = 'MERGED'
WHERE user_id = 1
  AND status = 'ACTIVE'
  AND id <> @target_cart_id;

-- Rimuove identificativi anonimi e relativi indici dal vecchio schema.
ALTER TABLE carts DROP INDEX uk_carts_anonymous_key;
ALTER TABLE carts DROP COLUMN anonymous_key;

ALTER TABLE orders DROP INDEX idx_orders_anon;
ALTER TABLE orders DROP COLUMN anonymous_key;

COMMIT;
