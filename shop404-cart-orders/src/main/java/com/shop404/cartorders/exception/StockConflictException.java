package com.shop404.cartorders.exception;

/** Conflitto di disponibilita restituito dal servizio catalogo durante il checkout. */
public class StockConflictException extends RuntimeException {
    public StockConflictException(String message) {
        super(message);
    }
}
