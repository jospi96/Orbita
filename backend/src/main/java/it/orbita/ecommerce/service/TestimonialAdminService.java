package it.orbita.ecommerce.service;

import java.util.List;
import java.util.UUID;

import it.orbita.ecommerce.dto.TestimonialRequest;
import it.orbita.ecommerce.dto.TestimonialResponse;

/** Sezione "Dicono di noi" di un'insegna. */
public interface TestimonialAdminService {

    List<TestimonialResponse> list(UUID storefrontId);

    TestimonialResponse create(UUID storefrontId, TestimonialRequest request);

    TestimonialResponse update(UUID id, TestimonialRequest request);

    void delete(UUID id);
}
