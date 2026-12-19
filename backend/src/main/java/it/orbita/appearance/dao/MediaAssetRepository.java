package it.orbita.appearance.dao;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.appearance.entity.MediaAsset;

/** Metadati delle immagini caricate; i byte stanno in {@code MediaStorage}. */
public interface MediaAssetRepository extends JpaRepository<MediaAsset, UUID> {}
