package com.example.maidbooking.repository;

import com.example.maidbooking.domain.Maid;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MaidRepository {
    Maid save(Maid maid);
    Optional<Maid> findById(UUID id);
    List<Maid> findAll();
}
