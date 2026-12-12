package com.coreAI.wildfire.alert;

// AlertRepository.countByStatusPerCamera sorgusunun bir satırı (JPQL "SELECT new ..." ile doldurulur)
public record CameraAlertCount(Integer cameraId, Long count) {}
