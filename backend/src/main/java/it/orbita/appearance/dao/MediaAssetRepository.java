package it.orbita.appearance.dao;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.appearance.entity.MediaAsset;

public interface MediaAssetRepository extends JpaRepository<MediaAsset, UUID> {}
