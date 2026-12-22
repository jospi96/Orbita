package it.orbita.marketplace.channel;

import java.io.StringWriter;
import java.math.RoundingMode;
import java.util.List;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

import it.orbita.marketplace.util.Texts;

/** Scrive un catalogo RSS 2.0 con i campi {@code g:}, letto sia da Google sia da Meta. */
final class ProductFeedWriter {

    private static final String NAMESPACE = "http://base.google.com/ns/1.0";
    private static final int MAX_DESCRIPTION = 5000;
    private static final int MAX_IMAGES = 10;

    /** Differenze tra i due cataloghi. */
    record Dialect(int maxTitle, String inStock, String outOfStock, boolean meta) {}

    private final StringWriter target = new StringWriter();
    private final Dialect dialect;
    private final XMLStreamWriter xml;

    private ProductFeedWriter(Dialect dialect) throws XMLStreamException {
        this.dialect = dialect;
        this.xml = XMLOutputFactory.newFactory().createXMLStreamWriter(target);
    }

    static String write(Dialect dialect, String shopName, String shopUrl, List<ChannelItem> items) {
        try {
            ProductFeedWriter writer = new ProductFeedWriter(dialect);
            writer.document(shopName, shopUrl, items);
            return writer.target.toString();
        } catch (XMLStreamException e) {
            throw new IllegalStateException("Catalogo non scritto", e);
        }
    }

    private void document(String shopName, String shopUrl, List<ChannelItem> items) throws XMLStreamException {
        xml.writeStartDocument("UTF-8", "1.0");
        xml.writeStartElement("rss");
        xml.writeAttribute("version", "2.0");
        xml.writeNamespace("g", NAMESPACE);
        xml.writeStartElement("channel");
        plain("title", shopName);
        plain("link", shopUrl);
        plain("description", "Catalogo di " + shopName);
        for (ChannelItem item : items) {
            item(item);
        }
        xml.writeEndElement();
        xml.writeEndElement();
        xml.writeEndDocument();
        xml.flush();
    }

    private void item(ChannelItem item) throws XMLStreamException {
        xml.writeStartElement("item");
        g("id", item.variantId().toString().replace("-", ""));
        g("title", item.titleWithOptions(dialect.maxTitle()));
        g("description", Texts.cut(item.description(), MAX_DESCRIPTION));
        g("link", item.link());
        if (!item.images().isEmpty()) {
            g("image_link", item.images().getFirst());
            for (String image : item.images().stream().skip(1).limit(MAX_IMAGES).toList()) {
                g("additional_image_link", image);
            }
        }
        g("availability", item.quantity() > 0 ? dialect.inStock() : dialect.outOfStock());
        g("price", item.price().setScale(2, RoundingMode.HALF_UP).toPlainString() + " " + item.currency());
        g("condition", "new");
        identifiers(item);
        if (!item.options().isEmpty()) {
            g("item_group_id", Texts.cut(item.groupCode(), 50));
        }
        if (item.category() != null) {
            g("google_product_category", item.category());
        }
        if (dialect.meta()) {
            g("quantity_to_sell_on_facebook", String.valueOf(item.quantity()));
        }
        xml.writeEndElement();
    }

    /** Senza codice a barre Google va avvisato, Meta si accontenta del codice interno. */
    private void identifiers(ChannelItem item) throws XMLStreamException {
        if (item.brand() != null) {
            g("brand", Texts.cut(item.brand(), 70));
        }
        if (item.gtin().isPresent()) {
            g("gtin", item.gtin().get());
        } else if (dialect.meta()) {
            g("mpn", item.sku());
        } else {
            g("identifier_exists", "no");
        }
    }

    private void plain(String name, String value) throws XMLStreamException {
        xml.writeStartElement(name);
        xml.writeCharacters(Texts.xmlSafe(value));
        xml.writeEndElement();
    }

    private void g(String name, String value) throws XMLStreamException {
        xml.writeStartElement("g", name, NAMESPACE);
        xml.writeCharacters(Texts.xmlSafe(value));
        xml.writeEndElement();
    }
}
