package com.shop404.cartorders.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

@XmlRootElement(name = "errore")
@XmlAccessorType(XmlAccessType.FIELD)
public class ApiErrorXml {
    @XmlElement(name = "messaggio")
    private String message;

    public ApiErrorXml() { }

    public ApiErrorXml(String message) {
        this.message = message == null ? "Errore" : message;
    }
}
