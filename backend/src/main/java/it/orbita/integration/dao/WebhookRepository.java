package it.orbita.integration.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.integration.entity.Webhook;

public interface WebhookRepository extends JpaRepository<Webhook, UUID> {

    List<Webhook> findAllByOrderByCreatedAtAsc();

    List<Webhook> findByActiveTrue();
}
