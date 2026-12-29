package com.trackit.investmentservice.property;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

//The register's XML as rows of fields. Empty fields are left out, and a point is "north east".
final class RegisterAnswer {

    static final class UnreadableException extends RuntimeException {
        UnreadableException(String reason) {
            super(reason);
        }
    }

    private static final String FIELDS = "http://mapserver.gis.umn.edu/mapserver";
    private static final String ROW = "lokale";

    private RegisterAnswer() {
    }

    static List<Map<String, String>> read(byte[] xml) {
        if (xml == null) throw new UnreadableException("An empty answer");
        List<Map<String, String>> rows = new ArrayList<>();
        try {
            XMLStreamReader reader = safeFactory().createXMLStreamReader(new ByteArrayInputStream(xml));
            boolean isAnswer = false;
            Map<String, String> row = null;
            String field = null;
            StringBuilder text = new StringBuilder();
            while (reader.hasNext()) {
                switch (reader.next()) {
                    case XMLStreamConstants.START_ELEMENT -> {
                        if (reader.getLocalName().equals("FeatureCollection")) isAnswer = true;
                        if (!FIELDS.equals(reader.getNamespaceURI())) break;
                        if (reader.getLocalName().equals(ROW)) row = new HashMap<>();
                        else field = reader.getLocalName();
                        text.setLength(0);
                    }
                    case XMLStreamConstants.CHARACTERS, XMLStreamConstants.CDATA -> text.append(reader.getText());
                    case XMLStreamConstants.END_ELEMENT -> {
                        if (row == null || !FIELDS.equals(reader.getNamespaceURI())) break;
                        if (reader.getLocalName().equals(ROW)) {
                            rows.add(row);
                            row = null;
                        } else if (field != null && !text.toString().isBlank()) {
                            row.put(field, text.toString().strip());
                        }
                        field = null;
                    }
                    default -> { }
                }
            }
            if (!isAnswer) throw new UnreadableException("Not an answer of the register");
            return rows;
        } catch (XMLStreamException e) {
            throw new UnreadableException("Not the XML that was asked for");
        }
    }

    //Without anything an XML file could load from elsewhere
    private static XMLInputFactory safeFactory() {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        return factory;
    }
}
