package com.example.fp.repository;

import com.example.fp.entity.TourGuide;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TourGuideRepository extends JpaRepository<TourGuide, Long> {
    List<TourGuide> findByCity(String city);
    List<TourGuide> findByName(String name);
}
