package com.shop404.cartorders.controller;

import com.shop404.cartorders.xml.JaxbXmlCodec;
import org.springframework.http.ResponseEntity;

/** Helper condiviso per costruire risposte HTTP XML. */
public final class XmlResponses {
    private XmlResponses() { }

    public static ResponseEntity<String> ok(String body) {
        return ResponseEntity.ok().contentType(JaxbXmlCodec.APPLICATION_XML_UTF8).body(body);
    }
}
