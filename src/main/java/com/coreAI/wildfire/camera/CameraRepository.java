package com.coreAI.wildfire.camera;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CameraRepository extends JpaRepository<Camera, Integer> {

    // Metodun adından sorgu: WHERE active = true ORDER BY id
    List<Camera> findByActiveTrueOrderById();

    // SELECT count(*) > 0 ... WHERE id = ? AND active = true (yayın açmadan önce kamera var mı?)
    boolean existsByIdAndActiveTrue(Integer id);
}
