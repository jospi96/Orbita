package it.orbita.marketing.dto;

import java.math.BigDecimal;
import java.util.List;

/** Pagina di promemoria con il riassunto degli ultimi 30 giorni. */
public record CartReminderPageResponse(
        List<CartReminderResponse> items, long total, int page, int size, Summary lastMonth) {

    /**
     * @param reminders promemoria mandati
     * @param carts carrelli diversi
     * @param orders ordini nati dai promemoria
     * @param revenue totale di quegli ordini in euro
     */
    public record Summary(long reminders, long carts, long orders, BigDecimal revenue) {}
}
