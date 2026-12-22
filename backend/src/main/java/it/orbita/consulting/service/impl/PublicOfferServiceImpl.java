package it.orbita.consulting.service.impl;

import java.util.UUID;
import java.util.function.Function;

import org.springframework.stereotype.Service;

import it.orbita.consulting.dao.OfferRepository;
import it.orbita.consulting.dto.OfferAnswerRequest;
import it.orbita.consulting.dto.OfferFile;
import it.orbita.consulting.dto.PublicOfferLine;
import it.orbita.consulting.dto.PublicOfferResponse;
import it.orbita.consulting.entity.Offer;
import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.service.PublicOfferService;
import it.orbita.consulting.util.OfferPdf;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.shared.tenancy.TenantTransactions;

/** Il link non dice di che azienda e': prima si cerca l'offerta in tutte, poi si lavora solo nella sua. */
@Service
class PublicOfferServiceImpl implements PublicOfferService {

    private final OfferRepository offers;
    private final OfferServiceImpl offerService;
    private final ClientCompanyServiceImpl clients;
    private final OfferMailServiceImpl mails;
    private final TenantStatus tenantStatus;
    private final TenantTransactions transactions;

    PublicOfferServiceImpl(
            OfferRepository offers,
            OfferServiceImpl offerService,
            ClientCompanyServiceImpl clients,
            OfferMailServiceImpl mails,
            TenantStatus tenantStatus,
            TenantTransactions transactions) {
        this.offers = offers;
        this.offerService = offerService;
        this.clients = clients;
        this.mails = mails;
        this.tenantStatus = tenantStatus;
        this.transactions = transactions;
    }

    @Override
    public PublicOfferResponse get(String token) {
        return withOffer(token, this::toResponse);
    }

    @Override
    public PublicOfferResponse answer(String token, OfferAnswerRequest request) {
        return withOffer(token, offer -> {
            if (offer.getRevision() != request.revision()) {
                throw new InvalidStateException(
                        ConsultingErrorCode.OFFER_CHANGED,
                        "L'offerta e' stata aggiornata: ricarica la pagina e rileggila");
            }
            if (offer.isExpired(mails.today())) {
                throw new BusinessRuleException(
                        ConsultingErrorCode.OFFER_EXPIRED, "L'offerta e' scaduta: chiedi di rinnovarla");
            }
            offerService.answer(offer, request.accepted(), request.name(), request.reason());
            mails.answered(offer);
            return toResponse(offer);
        });
    }

    @Override
    public OfferFile pdf(String token) {
        return withOffer(token, mails::pdf);
    }

    private <T> T withOffer(String token, Function<Offer, T> action) {
        Object[] place = transactions.acrossTenants(() -> offers.locate(token)).stream()
                .findFirst()
                .filter(row -> tenantStatus.isActive((UUID) row[0]))
                .orElseThrow(PublicOfferServiceImpl::notAvailable);
        return transactions.inTenant(
                (UUID) place[0],
                () -> offers.lockById((UUID) place[1])
                        .filter(Offer::isPublished)
                        .map(action)
                        .orElseThrow(PublicOfferServiceImpl::notAvailable));
    }

    private static ResourceNotFoundException notAvailable() {
        return new ResourceNotFoundException("Offerta", "il link non e' piu' valido");
    }

    private PublicOfferResponse toResponse(Offer o) {
        return new PublicOfferResponse(
                mails.companyName(),
                o.getNumber(),
                o.getRevision(),
                o.getStatus(),
                o.isExpired(mails.today()),
                clients.require(o.getClientId()).getName(),
                o.getContactName(),
                o.getTitle(),
                o.getStartsOn(),
                o.getEndsOn(),
                o.getValidUntil(),
                OfferPdf.payment(o.getPaymentDays(), o.isEndOfMonth()),
                o.getMessage(),
                o.getTerms(),
                o.getLines().stream()
                        .map(line -> new PublicOfferLine(
                                line.getEmployeeName(),
                                line.getDescription(),
                                line.getUnit(),
                                line.getRate(),
                                line.getQuantity(),
                                line.total()))
                        .toList(),
                o.total());
    }
}
