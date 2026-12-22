package it.orbita.marketing.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.springframework.web.util.HtmlUtils;

/**
 * Email con la grafica dell'azienda. Produce insieme l'HTML e il testo semplice. Gli stili stanno
 * dentro i tag e la struttura usa tabelle: molti programmi di posta ignorano il resto.
 */
public final class MailBody {

    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"]+[^\\s<>\".,;:!?)]");
    private static final String FONT = "font-family:Arial,Helvetica,sans-serif;";

    private final Brand brand;
    private final StringBuilder html = new StringBuilder();
    private final StringBuilder text = new StringBuilder();

    public MailBody(Brand brand) {
        this.brand = brand;
    }

    /** Aspetto dell'email: nome dell'insegna, colore principale e lingua. */
    public record Brand(String name, String color, String language) {}

    /** Testo scritto dall'azienda: una riga vuota separa i paragrafi, gli indirizzi diventano link. */
    public MailBody paragraphs(String content) {
        for (String paragraph : content.strip().split("\\R\\s*\\R")) {
            html.append("<p style=\"margin:0 0 16px;font-size:16px;line-height:1.6;color:#1f2933;\">")
                    .append(linked(paragraph.strip()))
                    .append("</p>");
            text.append(paragraph.strip()).append("\n\n");
        }
        return this;
    }

    public MailBody button(String label, String url) {
        html.append("<p style=\"margin:8px 0 24px;\"><a href=\"")
                .append(escape(url))
                .append("\" style=\"display:inline-block;padding:12px 24px;border-radius:8px;background:")
                .append(brand.color())
                .append(";color:#ffffff;text-decoration:none;font-weight:bold;font-size:16px;\">")
                .append(escape(label))
                .append("</a></p>");
        text.append(label).append(": ").append(url).append("\n\n");
        return this;
    }

    /** Articolo con foto, titolo, dettaglio (es. prezzo e quantita') e link facoltativo. */
    public MailBody item(@Nullable String imageUrl, String title, String detail, @Nullable String url) {
        String name = url == null
                ? escape(title)
                : "<a href=\"" + escape(url) + "\" style=\"color:#1f2933;text-decoration:none;\">" + escape(title)
                        + "</a>";
        String picture = imageUrl == null
                ? ""
                : "<img src=\"" + escape(imageUrl)
                        + "\" width=\"72\" alt=\"\" style=\"display:block;border-radius:8px;border:0;\">";
        html.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\"")
                .append(" style=\"border-top:1px solid #e4e7eb;\"><tr><td width=\"88\" style=\"padding:12px 0;\">")
                .append(picture)
                .append("</td><td style=\"padding:12px 0;font-size:15px;line-height:1.5;color:#1f2933;\"><strong>")
                .append(name)
                .append("</strong><br><span style=\"color:#52606d;\">")
                .append(escape(detail))
                .append("</span></td></tr></table>");
        text.append("- ").append(title).append(" (").append(detail).append(")\n");
        if (url != null) {
            text.append("  ").append(url).append('\n');
        }
        return this;
    }

    public MailBody space() {
        html.append("<div style=\"height:24px;\"></div>");
        text.append('\n');
        return this;
    }

    public String text(String footer) {
        return text.toString().strip() + "\n\n--\n" + footer;
    }

    /** Pagina completa; {@code footer} contiene i dati dell'azienda e il link per non ricevere altre email. */
    public String html(String footer) {
        return "<!doctype html><html lang=\"" + escape(brand.language())
                + "\"><head><meta charset=\"utf-8\"><meta name=\"viewport\""
                + " content=\"width=device-width,initial-scale=1\"></head>"
                + "<body style=\"margin:0;padding:0;background:#f4f5f7;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\"><tr>"
                + "<td align=\"center\" style=\"padding:24px 12px;" + FONT + "\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\""
                + " style=\"max-width:600px;background:#ffffff;border-radius:8px;\">"
                + "<tr><td style=\"padding:24px 32px;border-bottom:3px solid " + brand.color()
                + ";font-size:20px;font-weight:bold;color:#1f2933;\">" + escape(brand.name()) + "</td></tr>"
                + "<tr><td style=\"padding:28px 32px 12px;\">" + html + "</td></tr>"
                + "<tr><td style=\"padding:20px 32px 28px;font-size:12px;line-height:1.6;color:#616e7c;\">"
                + linked(footer) + "</td></tr></table></td></tr></table></body></html>";
    }

    /** Testo con gli a capo e gli indirizzi cliccabili; tutto il resto e' neutralizzato. */
    private String linked(String content) {
        StringBuilder result = new StringBuilder();
        Matcher matcher = URL.matcher(content);
        int from = 0;
        while (matcher.find()) {
            String url = escape(matcher.group());
            result.append(escape(content.substring(from, matcher.start())))
                    .append("<a href=\"")
                    .append(url)
                    .append("\" style=\"color:")
                    .append(brand.color())
                    .append(";\">")
                    .append(url)
                    .append("</a>");
            from = matcher.end();
        }
        return result.append(escape(content.substring(from))).toString().replace("\n", "<br>");
    }

    private static String escape(String value) {
        return HtmlUtils.htmlEscape(value, "UTF-8");
    }
}
