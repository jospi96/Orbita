package it.orbita.ecommerce.service.impl;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import it.orbita.ecommerce.dao.ExchangeRateRepository;
import it.orbita.ecommerce.dto.ExchangeRateResponse;
import it.orbita.ecommerce.entity.ExchangeRate;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.service.ExchangeRateService;
import it.orbita.shared.exception.BusinessRuleException;

/** Cambi del giorno della BCE; i prezzi convertiti si arrotondano al centesimo. */
@Service
@Transactional(readOnly = true)
class ExchangeRateServiceImpl implements ExchangeRateService {

    private static final Logger LOG = LoggerFactory.getLogger(ExchangeRateServiceImpl.class);
    private static final String ECB_SOURCE = "ECB";

    private final ExchangeRateRepository rates;
    private final String ecbUrl;

    ExchangeRateServiceImpl(
            ExchangeRateRepository rates,
            @Value("${orbita.shop.exchange-rates.url:https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml}")
                    String ecbUrl) {
        this.rates = rates;
        this.ecbUrl = ecbUrl;
    }

    @Override
    public List<ExchangeRateResponse> list() {
        return rates.findAllByOrderByCurrencyAsc().stream()
                .map(r -> new ExchangeRateResponse(r.getCurrency(), r.getRate(), r.getRateDate(), r.getSource()))
                .toList();
    }

    @Override
    public boolean supports(String currency) {
        return BASE_CURRENCY.equals(currency) || rates.findByCurrency(currency).isPresent();
    }

    @Override
    public BigDecimal convert(BigDecimal euros, String currency) {
        return euros.multiply(rate(currency)).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal toEuros(BigDecimal amount, String currency) {
        return amount.divide(rate(currency), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal rate(String currency) {
        if (BASE_CURRENCY.equals(currency)) {
            return BigDecimal.ONE;
        }
        return rates.findByCurrency(currency)
                .map(ExchangeRate::getRate)
                .orElseThrow(() -> new BusinessRuleException(
                        EcommerceErrorCode.CURRENCY_NOT_AVAILABLE, "Non c'e' un cambio per la valuta " + currency));
    }

    @Override
    @Transactional
    public void store(Map<String, BigDecimal> newRates, LocalDate date, String source) {
        newRates.forEach((currency, rate) -> rates.findByCurrency(currency)
                .ifPresentOrElse(
                        existing -> existing.update(rate, date, source),
                        () -> rates.save(new ExchangeRate(currency, rate, date, source))));
    }

    @Override
    @Transactional
    public int refreshFromEcb() {
        try {
            HttpResponse<byte[]> response = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .build()
                    .send(
                            HttpRequest.newBuilder(URI.create(ecbUrl))
                                    .timeout(Duration.ofSeconds(20))
                                    .build(),
                            HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                LOG.warn("Cambi BCE non disponibili: risposta {}", response.statusCode());
                return 0;
            }
            Parsed parsed = parse(response.body());
            store(parsed.rates(), parsed.date(), ECB_SOURCE);
            return parsed.rates().size();
        } catch (IOException | SAXException | ParserConfigurationException | RuntimeException e) {
            LOG.warn("Aggiornamento dei cambi BCE non riuscito: {}", e.toString());
            return 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return 0;
        }
    }

    record Parsed(LocalDate date, Map<String, BigDecimal> rates) {}

    /** Legge il feed della BCE (senza DTD ed entita' esterne): un nodo Cube con la data e uno per valuta. */
    static Parsed parse(byte[] xml) throws IOException, SAXException, ParserConfigurationException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setNamespaceAware(true);
        NodeList cubes = factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml))
                .getElementsByTagNameNS("*", "Cube");
        LocalDate date = null;
        Map<String, BigDecimal> parsed = new LinkedHashMap<>();
        for (int i = 0; i < cubes.getLength(); i++) {
            Element cube = (Element) cubes.item(i);
            if (cube.hasAttribute("time")) {
                date = LocalDate.parse(cube.getAttribute("time"));
            } else if (cube.hasAttribute("currency") && cube.hasAttribute("rate")) {
                parsed.put(cube.getAttribute("currency"), new BigDecimal(cube.getAttribute("rate")));
            }
        }
        if (date == null || parsed.isEmpty()) {
            throw new IOException("Il feed della BCE non contiene cambi");
        }
        return new Parsed(date, parsed);
    }
}
