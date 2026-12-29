package com.shop404.cartorders.exception;

import java.math.BigDecimal;
import java.util.List;

/**
 * Segnala che almeno un prezzo del carrello è cambiato rispetto all'ultimo
 * aggiornamento mostrato all'utente: il checkout si blocca finché non viene
 * confermata l'accettazione dei nuovi prezzi.
 */
public class PriceChangedException extends RuntimeException {
    /** Dettaglio di un prodotto con prezzo modificato. */
    public record Variazione(Long productId, String productName, BigDecimal oldPrice, BigDecimal newPrice, int quantity) { }

    private final List<Variazione> variazioni;
    private final BigDecimal oldTotal;
    private final BigDecimal newTotal;

    public PriceChangedException(List<Variazione> variazioni, BigDecimal oldTotal, BigDecimal newTotal) {
        super("Prezzi modificati: conferma richiesta prima di continuare");
        this.variazioni = List.copyOf(variazioni);
        this.oldTotal = oldTotal;
        this.newTotal = newTotal;
    }

    public List<Variazione> getVariazioni() { return variazioni; }
    public BigDecimal getOldTotal() { return oldTotal; }
    public BigDecimal getNewTotal() { return newTotal; }
}
