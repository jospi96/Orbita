package it.orbita.billing.util;

import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.entity.DocumentLine;
import it.orbita.billing.entity.Recipient;
import it.orbita.billing.entity.Seller;
import it.orbita.billing.entity.VatSummary;
import it.orbita.shared.util.LatinText;

/**
 * File XML della fattura elettronica tra privati (formato FPR12). Gli elementi seguono l'ordine del
 * tracciato dell'Agenzia delle Entrate; gli importi sono sempre positivi, anche nelle note di credito.
 */
public final class FatturaPaXml {

    static final String NAMESPACE = "http://ivaservizi.agenziaentrate.gov.it/docs/xsd/fatture/v1.2";
    private static final String PREFIX = "p";
    private static final String FORMAT = "FPR12";
    private static final String NO_CODE = "0000000";
    private static final String FOREIGN_CODE = "XXXXXXX";
    private static final Pattern FOREIGN_VAT_ID = Pattern.compile("([A-Z]{2})(.+)");

    private final XMLStreamWriter out;

    private FatturaPaXml(XMLStreamWriter out) {
        this.out = out;
    }

    /** Chi trasmette il file (codice fiscale) e progressivo dell'invio. */
    public record Transmission(String transmitterId, String progressive) {}

    public static String write(BillingDocument document, Transmission transmission) {
        StringWriter text = new StringWriter();
        try {
            XMLStreamWriter writer = XMLOutputFactory.newFactory().createXMLStreamWriter(text);
            new FatturaPaXml(writer).document(document, transmission);
            writer.close();
        } catch (XMLStreamException e) {
            throw new IllegalStateException("File XML della fattura non generato", e);
        }
        return text.toString();
    }

    private void document(BillingDocument document, Transmission transmission) throws XMLStreamException {
        out.writeStartDocument("UTF-8", "1.0");
        out.writeStartElement(PREFIX, "FatturaElettronica", NAMESPACE);
        out.writeNamespace(PREFIX, NAMESPACE);
        out.writeAttribute("versione", FORMAT);
        open("FatturaElettronicaHeader");
        transmission(document.getRecipient(), transmission);
        seller(document.getSeller());
        recipient(document.getRecipient());
        close();
        open("FatturaElettronicaBody");
        general(document);
        goods(document);
        payment(document);
        close();
        out.writeEndElement();
        out.writeEndDocument();
    }

    private void transmission(Recipient recipient, Transmission transmission) throws XMLStreamException {
        open("DatiTrasmissione");
        open("IdTrasmittente");
        text("IdPaese", "IT", 2);
        text("IdCodice", transmission.transmitterId(), 28);
        close();
        text("ProgressivoInvio", transmission.progressive(), 10);
        text("FormatoTrasmissione", FORMAT, 5);
        String code = recipient.getSdiCode() == null ? NO_CODE : recipient.getSdiCode();
        text("CodiceDestinatario", recipient.isItalian() ? code : FOREIGN_CODE, 7);
        if (recipient.isItalian() && code.equals(NO_CODE)) {
            text("PECDestinatario", recipient.getPec(), 256);
        }
        close();
    }

    private void seller(Seller seller) throws XMLStreamException {
        open("CedentePrestatore");
        open("DatiAnagrafici");
        vatId("IT", seller.getVatId());
        text("CodiceFiscale", seller.getTaxCode(), 16);
        name(seller.getName());
        text("RegimeFiscale", seller.getRegime(), 4);
        close();
        open("Sede");
        text("Indirizzo", seller.getLine(), 60);
        text("CAP", seller.getPostalCode(), 5);
        text("Comune", seller.getCity(), 60);
        text("Provincia", seller.getProvince(), 2);
        text("Nazione", "IT", 2);
        close();
        if (seller.getReaOffice() != null && seller.getReaNumber() != null) {
            open("IscrizioneREA");
            text("Ufficio", seller.getReaOffice(), 2);
            text("NumeroREA", seller.getReaNumber(), 20);
            text("StatoLiquidazione", "LN", 2);
            close();
        }
        close();
    }

    private void recipient(Recipient recipient) throws XMLStreamException {
        open("CessionarioCommittente");
        open("DatiAnagrafici");
        if (recipient.isItalian()) {
            if (recipient.getVatId() != null) {
                vatId("IT", recipient.getVatId());
            }
            text("CodiceFiscale", recipient.getTaxCode(), 16);
        } else {
            foreignId(recipient);
        }
        name(recipient.getName());
        close();
        open("Sede");
        boolean italianPostalCode = recipient.getPostalCode().matches("\\d{5}");
        String line = recipient.isItalian() || italianPostalCode
                ? recipient.getLine()
                : recipient.getPostalCode() + " " + recipient.getLine();
        text("Indirizzo", line, 60);
        text("CAP", italianPostalCode ? recipient.getPostalCode() : "00000", 5);
        text("Comune", recipient.getCity(), 60);
        String province = recipient.getProvince();
        if (recipient.isItalian() && province != null && province.matches("[A-Za-z]{2}")) {
            text("Provincia", province.toUpperCase(Locale.ROOT), 2);
        }
        text("Nazione", recipient.getCountry(), 2);
        close();
        close();
    }

    /** All'estero basta un identificativo: partita IVA, codice fiscale o, se manca, sette zeri. */
    private void foreignId(Recipient recipient) throws XMLStreamException {
        String id = recipient.getVatId();
        Matcher prefixed = id == null ? null : FOREIGN_VAT_ID.matcher(id);
        if (prefixed != null && prefixed.matches()) {
            vatId(prefixed.group(1), prefixed.group(2));
        } else if (id != null) {
            vatId(recipient.getCountry(), id);
        } else {
            vatId(recipient.getCountry(), Objects.requireNonNullElse(recipient.getTaxCode(), NO_CODE));
        }
    }

    private void general(BillingDocument document) throws XMLStreamException {
        open("DatiGenerali");
        open("DatiGeneraliDocumento");
        text("TipoDocumento", document.getType().code(), 4);
        text("Divisa", "EUR", 3);
        text("Data", document.getIssueDate().toString(), 10);
        text("Numero", document.getNumber(), 20);
        if (document.getStampDuty().signum() > 0) {
            open("DatiBollo");
            text("BolloVirtuale", "SI", 2);
            text("ImportoBollo", money(document.getStampDuty()), 15);
            close();
        }
        text("ImportoTotaleDocumento", money(document.getTotal()), 15);
        text("Causale", document.describe(), 200);
        text("Causale", document.getReason(), 200);
        close();
        purchaseOrders(document.getLines());
        BillingDocument related = document.getRelated();
        if (related != null) {
            open("DatiFattureCollegate");
            text("IdDocumento", related.getNumber(), 20);
            text("Data", related.getIssueDate().toString(), 10);
            close();
        }
        close();
    }

    /** Ordini del cliente; con piu' di uno, ognuno elenca le sue righe. */
    private void purchaseOrders(List<DocumentLine> lines) throws XMLStreamException {
        Map<String, List<Integer>> orders = new LinkedHashMap<>();
        for (int i = 0; i < lines.size(); i++) {
            String order = lines.get(i).getPurchaseOrder();
            if (order != null) {
                orders.computeIfAbsent(order, key -> new ArrayList<>()).add(i + 1);
            }
        }
        for (Map.Entry<String, List<Integer>> order : orders.entrySet()) {
            open("DatiOrdineAcquisto");
            if (order.getValue().size() < lines.size()) {
                for (Integer line : order.getValue()) {
                    text("RiferimentoNumeroLinea", line.toString(), 4);
                }
            }
            text("IdDocumento", order.getKey(), 20);
            close();
        }
    }

    private void goods(BillingDocument document) throws XMLStreamException {
        Map<BigDecimal, VatSummary> byRate = new TreeMap<>();
        document.getVatSummary().forEach(vat -> byRate.put(vat.getRate(), vat));
        open("DatiBeniServizi");
        int number = 1;
        for (DocumentLine line : document.getLines()) {
            line(number++, line, byRate.get(line.getRate()), document.getRecipient());
        }
        for (VatSummary vat : italianSummary(document.getVatSummary())) {
            open("DatiRiepilogo");
            text("AliquotaIVA", money(vat.getRate()), 6);
            text("Natura", vat.getNature(), 4);
            text("ImponibileImporto", money(vat.getTaxable()), 15);
            text("Imposta", money(vat.getVat()), 15);
            if (vat.getNature() == null) {
                text("EsigibilitaIVA", "I", 1);
            }
            text("RiferimentoNormativo", vat.getNote(), 100);
            close();
        }
        close();
    }

    private void line(int number, DocumentLine line, VatSummary vat, Recipient recipient) throws XMLStreamException {
        open("DettaglioLinee");
        text("NumeroLinea", Integer.toString(number), 4);
        if (line.getCode() != null) {
            open("CodiceArticolo");
            text("CodiceTipo", "SKU", 35);
            text("CodiceValore", line.getCode(), 35);
            close();
        }
        text("Descrizione", line.getDescription(), 1000);
        text("Quantita", money(line.getQuantity()), 21);
        text("UnitaMisura", line.getUnit(), 10);
        text("PrezzoUnitario", precise(line.getUnitPrice()), 21);
        text("PrezzoTotale", precise(line.getTotal()), 21);
        text("AliquotaIVA", money(vat.isForeignVat() ? BigDecimal.ZERO : line.getRate()), 6);
        text("Natura", vat.getNature(), 4);
        if (vat.isForeignVat()) {
            // L'IVA del paese di destinazione si versa con l'OSS: qui e' solo un'informazione.
            open("AltriDatiGestionali");
            text("TipoDato", "OSS", 10);
            text("RiferimentoTesto", "Aliquota IVA " + recipient.getCountry(), 60);
            text("RiferimentoNumero", money(line.getRate()), 21);
            close();
        }
        close();
    }

    /** Il riepilogo per lo SDI: le aliquote estere diventano operazioni senza imposta italiana, unite per natura. */
    private static List<VatSummary> italianSummary(List<VatSummary> summary) {
        Map<String, VatSummary> merged = new LinkedHashMap<>();
        for (VatSummary vat : summary) {
            VatSummary italian = vat.isForeignVat()
                    ? new VatSummary(
                            BigDecimal.ZERO, false, vat.getNature(), vat.getNote(), vat.getTaxable(), BigDecimal.ZERO)
                    : vat;
            merged.merge(
                    italian.getRate().stripTrailingZeros().toPlainString() + "|" + italian.getNature(),
                    italian,
                    (a, b) -> new VatSummary(
                            a.getRate(),
                            false,
                            a.getNature(),
                            a.getNote(),
                            a.getTaxable().add(b.getTaxable()),
                            a.getVat().add(b.getVat())));
        }
        return List.copyOf(merged.values());
    }

    private void payment(BillingDocument document) throws XMLStreamException {
        open("DatiPagamento");
        text("CondizioniPagamento", "TP02", 4);
        open("DettaglioPagamento");
        text("ModalitaPagamento", document.getPaymentCode(), 4);
        if (document.getDueOn() != null) {
            text("DataScadenzaPagamento", document.getDueOn().toString(), 10);
        }
        text("ImportoPagamento", money(document.getTotal()), 15);
        text("IBAN", document.getIban(), 34);
        close();
        close();
    }

    private void vatId(String country, String code) throws XMLStreamException {
        open("IdFiscaleIVA");
        text("IdPaese", country, 2);
        text("IdCodice", code, 28);
        close();
    }

    private void name(String name) throws XMLStreamException {
        open("Anagrafica");
        text("Denominazione", name, 80);
        close();
    }

    private void open(String element) throws XMLStreamException {
        out.writeStartElement(element);
    }

    private void close() throws XMLStreamException {
        out.writeEndElement();
    }

    private void text(String element, @Nullable String value, int max) throws XMLStreamException {
        String clean = value == null ? "" : LatinText.clean(value);
        if (clean.isEmpty()) {
            return;
        }
        open(element);
        out.writeCharacters(clean.length() > max ? clean.substring(0, max).strip() : clean);
        close();
    }

    private static String money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String precise(BigDecimal amount) {
        return amount.setScale(8, RoundingMode.HALF_UP).toPlainString();
    }
}
