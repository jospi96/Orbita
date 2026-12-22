package it.orbita.marketing.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MailBodyTest {

    private final MailBody mail = new MailBody(new MailBody.Brand("Bar & Co", "#0f5e5a", "it"));

    @Test
    void paragraphsBecomeSafeHtmlAndPlainText() {
        mail.paragraphs("Ciao <b>Anna</b>,\nbentornata.\n\n\nGuarda https://example.com/a?b=1&c=2.");

        String html = mail.html("Disiscriviti: https://example.com/x");
        assertThat(html)
                .contains("Bar &amp; Co", "Ciao &lt;b&gt;Anna&lt;/b&gt;,<br>bentornata.")
                .contains("href=\"https://example.com/a?b=1&amp;c=2\"")
                .contains("href=\"https://example.com/x\"")
                .doesNotContain("<b>");
        assertThat(mail.text("Piede"))
                .isEqualTo("Ciao <b>Anna</b>,\nbentornata.\n\nGuarda https://example.com/a?b=1&c=2.\n\n--\nPiede");
    }

    @Test
    void buttonsAndItemsKeepTheirLinksInTheTextToo() {
        mail.item(null, "Maglietta", "20,00 EUR", "https://example.com/p").button("Compra", "https://example.com/c");

        assertThat(mail.text(""))
                .contains("- Maglietta (20,00 EUR)\n  https://example.com/p", "Compra: https://example.com/c");
        assertThat(mail.html("")).contains("background:#0f5e5a").doesNotContain("<img");
    }
}
