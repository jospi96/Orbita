package it.orbita.marketplace.channel;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProductFeedWriterTest {

    @Test
    void escapesTextsAndFollowsTheRulesOfEachCatalogue() {
        String google = new GoogleShoppingFeed()
                .render("Negozio", "https://negozio.example", List.of(ChannelItems.shirt("4006381333931")));
        assertThat(google)
                .contains("xmlns:g=\"http://base.google.com/ns/1.0\"")
                .contains("<g:title>Maglietta &amp; co - M</g:title>")
                .contains("<g:description>Cotone &lt;bio&gt;</g:description>")
                .contains("<g:additional_image_link>https://negozio.example/b.png<")
                .contains("<g:gtin>4006381333931<")
                .contains("<g:item_group_id>MAG<")
                .contains("<g:google_product_category>15687<")
                .doesNotContain("identifier_exists");

        assertThat(new GoogleShoppingFeed().render("N", "", List.of(ChannelItems.shirt("123"))))
                .contains("<g:identifier_exists>no<");
        assertThat(new MetaCatalogFeed().render("N", "", List.of(ChannelItems.shirt("123"))))
                .contains("<g:mpn>MAGM<")
                .doesNotContain("identifier_exists");
    }
}
