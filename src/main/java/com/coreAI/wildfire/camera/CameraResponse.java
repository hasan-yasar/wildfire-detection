package com.coreAI.wildfire.camera;

/**
 * GET /api/cameras cevabındaki bir kamera.
 *
 * @param liveAlarm  Flask şu an bu kamerada alarm veriyor mu? null = bilinmiyor (Flask'a ulaşılamıyor)
 * @param openAlerts bu kameradaki bakılmamış (NEW) alarm sayısı
 */
public record CameraResponse(int id, String name, Boolean liveAlarm, long openAlerts) {}
