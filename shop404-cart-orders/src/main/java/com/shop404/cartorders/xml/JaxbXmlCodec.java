package com.shop404.cartorders.xml;

import org.springframework.http.MediaType;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class JaxbXmlCodec {
    public static final MediaType APPLICATION_XML_UTF8 = MediaType.parseMediaType("application/xml;charset=UTF-8");
    private static final ConcurrentMap<Class<?>, JAXBContext> CONTEXTS = new ConcurrentHashMap<>();

    private JaxbXmlCodec() { }

    public static String marshal(Object value) {
        try {
            Marshaller marshaller = contextFor(value.getClass()).createMarshaller();
            marshaller.setProperty(Marshaller.JAXB_ENCODING, "UTF-8");
            marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, true);
            StringWriter writer = new StringWriter();
            marshaller.marshal(value, writer);
            return writer.toString();
        } catch (JAXBException e) {
            throw new IllegalStateException("Impossibile generare la risposta XML", e);
        }
    }

    public static <T> T unmarshal(String xml, Class<T> type) throws JAXBException {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty("javax.xml.stream.isSupportingExternalEntities", false);
        try {
            XMLStreamReader reader = factory.createXMLStreamReader(new StringReader(xml));
            try {
                return contextFor(type).createUnmarshaller().unmarshal(reader, type).getValue();
            } finally {
                reader.close();
            }
        } catch (XMLStreamException e) {
            throw new JAXBException("Impossibile leggere la risposta XML", e);
        }
    }

    private static JAXBContext contextFor(Class<?> type) {
        return CONTEXTS.computeIfAbsent(type, key -> {
            try {
                return JAXBContext.newInstance(key);
            } catch (JAXBException e) {
                throw new IllegalStateException("Impossibile inizializzare JAXB per " + key.getName(), e);
            }
        });
    }
}
