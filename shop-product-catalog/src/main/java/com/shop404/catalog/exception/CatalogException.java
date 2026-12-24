package com.shop404.catalog.exception;

public class CatalogException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public CatalogException(String message, Throwable cause) { super(message, cause); }
    public CatalogException(String message) { super(message); }
}
