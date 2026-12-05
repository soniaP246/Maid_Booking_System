package com.example.maidbooking.repository.memory;

import com.example.maidbooking.domain.Maid;
import com.example.maidbooking.repository.MaidRepository;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryMaidRepository implements MaidRepository {
    private final Map<UUID, Maid> data = new ConcurrentHashMap<>();
    public Maid save(Maid maid) { data.put(maid.id(), maid); return maid; }
    public Optional<Maid> findById(UUID id) { return Optional.ofNullable(data.get(id)); }
    public List<Maid> findAll() { return List.copyOf(data.values()); }
}
