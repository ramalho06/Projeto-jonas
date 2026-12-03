package com.example.jonas_project.material.repository;

import com.example.jonas_project.material.entity.Material;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MaterialRepository extends JpaRepository<Material, Long> {
    List<Material> findAllByOrderByNomeAscIdAsc();
}
