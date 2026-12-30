package com.shop404.cartorders.exception;

import com.shop404.cartorders.xml.ApiErrorXml;
import com.shop404.cartorders.xml.JaxbXmlCodec;
import com.shop404.cartorders.xml.PriceChangeErrorXml;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<String> notFound(NotFoundException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(CatalogUnavailableException.class)
    ResponseEntity<String> unavailable(CatalogUnavailableException e) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(PriceChangedException.class)
    ResponseEntity<String> priceChanged(PriceChangedException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(JaxbXmlCodec.APPLICATION_XML_UTF8)
                .body(JaxbXmlCodec.marshal(new PriceChangeErrorXml(e)));
    }

    @ExceptionHandler(StockConflictException.class)
    ResponseEntity<String> stockConflict(StockConflictException e) {
        return error(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<String> badRequest(IllegalArgumentException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage() == null ? "Richiesta non valida" : e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<String> unreadableBody(HttpMessageNotReadableException e) {
        return error(HttpStatus.BAD_REQUEST, "Richiesta non valida");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<String> missingParameter(MissingServletRequestParameterException e) {
        return error(HttpStatus.BAD_REQUEST, "Parametro obbligatorio mancante: " + e.getParameterName());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<String> badType(MethodArgumentTypeMismatchException e) {
        return error(HttpStatus.BAD_REQUEST, "Parametro non valido: " + e.getName());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<String> methodNotAllowed(HttpRequestMethodNotSupportedException e) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, "Metodo HTTP non supportato");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<String> unsupportedMediaType(HttpMediaTypeNotSupportedException e) {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo di contenuto non supportato");
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    ResponseEntity<String> notAcceptable(HttpMediaTypeNotAcceptableException e) {
        return error(HttpStatus.NOT_ACCEPTABLE, "Tipo di risposta non supportato");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<String> resourceNotFound(NoResourceFoundException e) {
        return error(HttpStatus.NOT_FOUND, "Risorsa non trovata");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<String> serverError(Exception e) {
        log.error("Errore API", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Errore interno del servizio");
    }

    private ResponseEntity<String> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(JaxbXmlCodec.APPLICATION_XML_UTF8)
                .body(JaxbXmlCodec.marshal(new ApiErrorXml(message)));
    }
}
