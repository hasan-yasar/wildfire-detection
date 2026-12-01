package com.coreAI.wildfire.camera;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * "cameras" tablosunun Java karşılığı.
 * Kameralar Flyway ile eklenir; uygulama sadece okur.
 */
@Entity
@Table(name = "cameras")
public class Camera {

    // Numarayı biz üretmiyoruz, Ferit'in sistemindeki kamera numarası (CAM 3 → 3)
    @Id
    private Integer id;

    @Column(nullable = false, length = 100)
    private String name;

    private Double latitude;

    private Double longitude;

    @Column(nullable = false)
    private boolean active;

    // Bu değeri veritabanı dolduruyor (DEFAULT now()); Java tarafı asla yazmasın
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    // JPA'nın nesneyi oluşturabilmesi için boş constructor gerekli.
    // protected: bizim kodumuz yanlışlıkla boş bir Camera oluşturamasın.
    protected Camera() {
    }

    public Integer getId() { return id; }
    public String getName() { return name; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
}