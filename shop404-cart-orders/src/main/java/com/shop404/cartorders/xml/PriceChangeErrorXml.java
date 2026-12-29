package com.shop404.cartorders.xml;

import com.shop404.cartorders.exception.PriceChangedException;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Risposta XML 409 con il dettaglio delle variazioni di prezzo per la conferma dell'utente. */
@XmlRootElement(name = "errore")
@XmlAccessorType(XmlAccessType.FIELD)
public class PriceChangeErrorXml {
    @XmlElement(name = "codice")
    private String code = "PREZZI_MODIFICATI";

    @XmlElement(name = "messaggio")
    private String message;

    @XmlElement(name = "totalePrecedente")
    private BigDecimal oldTotal;

    @XmlElement(name = "totaleAttuale")
    private BigDecimal newTotal;

    @XmlElement(name = "variazione")
    private List<VariazioneXml> variazioni = new ArrayList<>();

    public PriceChangeErrorXml() { }

    public PriceChangeErrorXml(PriceChangedException exception) {
        this.message = "Alcuni prezzi sono cambiati rispetto all'ultimo aggiornamento del carrello. "
                + "Conferma per continuare con i nuovi prezzi.";
        this.oldTotal = exception.getOldTotal();
        this.newTotal = exception.getNewTotal();
        for (PriceChangedException.Variazione variazione : exception.getVariazioni()) {
            this.variazioni.add(new VariazioneXml(variazione));
        }
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class VariazioneXml {
        @XmlElement(name = "prodottoId")
        private Long productId;

        @XmlElement(name = "nome")
        private String name;

        @XmlElement(name = "prezzoPrecedente")
        private BigDecimal oldPrice;

        @XmlElement(name = "prezzoAttuale")
        private BigDecimal newPrice;

        @XmlElement(name = "quantita")
        private int quantity;

        public VariazioneXml() { }

        VariazioneXml(PriceChangedException.Variazione variazione) {
            this.productId = variazione.productId();
            this.name = variazione.productName();
            this.oldPrice = variazione.oldPrice();
            this.newPrice = variazione.newPrice();
            this.quantity = variazione.quantity();
        }
    }
}
