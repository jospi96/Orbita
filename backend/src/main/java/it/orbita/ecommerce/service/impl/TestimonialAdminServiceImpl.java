package it.orbita.ecommerce.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.StorefrontRepository;
import it.orbita.ecommerce.dao.TestimonialRepository;
import it.orbita.ecommerce.dto.TestimonialRequest;
import it.orbita.ecommerce.dto.TestimonialResponse;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.entity.Testimonial;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.service.TestimonialAdminService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
class TestimonialAdminServiceImpl implements TestimonialAdminService {

    private final TestimonialRepository testimonials;
    private final StorefrontRepository storefronts;

    TestimonialAdminServiceImpl(TestimonialRepository testimonials, StorefrontRepository storefronts) {
        this.testimonials = testimonials;
        this.storefronts = storefronts;
    }

    @Override
    public List<TestimonialResponse> list(UUID storefrontId) {
        requireStorefront(storefrontId);
        return testimonials.findByStorefrontIdOrderByPositionAscCreatedAtAsc(storefrontId).stream()
                .map(TestimonialAdminServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public TestimonialResponse create(UUID storefrontId, TestimonialRequest request) {
        Storefront storefront = requireStorefront(storefrontId);
        requireLanguage(storefront, request);
        return toResponse(testimonials.save(new Testimonial(
                storefrontId,
                request.author(),
                request.role(),
                request.body(),
                request.rating(),
                request.language(),
                request.position(),
                request.active())));
    }

    @Override
    @Transactional
    public TestimonialResponse update(UUID id, TestimonialRequest request) {
        Testimonial testimonial =
                testimonials.findById(id).orElseThrow(() -> new ResourceNotFoundException("Opinione", id));
        requireLanguage(requireStorefront(testimonial.getStorefrontId()), request);
        testimonial.update(
                request.author(),
                request.role(),
                request.body(),
                request.rating(),
                request.language(),
                request.position(),
                request.active());
        return toResponse(testimonial);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        testimonials.delete(testimonials.findById(id).orElseThrow(() -> new ResourceNotFoundException("Opinione", id)));
    }

    private static void requireLanguage(Storefront storefront, TestimonialRequest request) {
        if (request.language() != null && !storefront.getLanguages().contains(request.language())) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.LANGUAGE_NOT_ENABLED,
                    "La lingua " + request.language() + " non e' attiva nell'insegna");
        }
    }

    private Storefront requireStorefront(UUID id) {
        return storefronts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Insegna", id));
    }

    private static TestimonialResponse toResponse(Testimonial t) {
        return new TestimonialResponse(
                t.getId(),
                t.getStorefrontId(),
                t.getAuthor(),
                t.getRole(),
                t.getBody(),
                t.getRating(),
                t.getLanguage(),
                t.getPosition(),
                t.isActive());
    }
}
