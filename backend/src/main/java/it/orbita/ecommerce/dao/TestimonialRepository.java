package it.orbita.ecommerce.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.Testimonial;

public interface TestimonialRepository extends JpaRepository<Testimonial, UUID> {

    List<Testimonial> findByStorefrontIdOrderByPositionAscCreatedAtAsc(UUID storefrontId);

    List<Testimonial> findByStorefrontIdAndActiveTrueOrderByPositionAscCreatedAtAsc(UUID storefrontId);
}
