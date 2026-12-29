package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.OrderResponse;

/** Checkout use-case contract. */
public interface CheckoutService {
    /**
     * Esegue il checkout. Se {@code accettaModifichePrezzo} è false e almeno un prezzo è
     * cambiato rispetto all'ultimo aggiornamento del carrello mostrato all'utente, lancia
     * {@link com.shop404.cartorders.exception.PriceChangedException} (HTTP 409): il cliente
     * deve confermare i nuovi prezzi ritentando con il flag a true.
     */
    OrderResponse checkout(boolean accettaModifichePrezzo);
}
