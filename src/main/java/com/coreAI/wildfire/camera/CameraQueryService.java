package com.coreAI.wildfire.camera;

import com.coreAI.wildfire.alert.AlertRepository;
import com.coreAI.wildfire.alert.AlertStatus;
import com.coreAI.wildfire.alert.CameraAlertCount;
import com.coreAI.wildfire.flask.FlaskPoller;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Mobildeki kamera ızgarasının okuduğu bilgiler: kameralar + canlı durum (poller) + bakılmamış alarmlar (DB)
@Service
public class CameraQueryService {

    private final CameraRepository cameraRepository;
    private final AlertRepository alertRepository;
    private final FlaskPoller flaskPoller;

    public CameraQueryService(CameraRepository cameraRepository, AlertRepository alertRepository,
                              FlaskPoller flaskPoller) {
        this.cameraRepository = cameraRepository;
        this.alertRepository = alertRepository;
        this.flaskPoller = flaskPoller;
    }

    @Transactional(readOnly = true)
    public List<CameraResponse> list() {
        // 2 sorgu (kameralar + gruplanmış sayım), kamera sayısı kadar sorgu değil (N+1 yok)
        Map<Integer, Long> openAlerts = alertRepository.countByStatusPerCamera(AlertStatus.NEW).stream()
                .collect(Collectors.toMap(CameraAlertCount::cameraId, CameraAlertCount::count));
        Map<Integer, Boolean> liveAlarms = flaskPoller.currentAlarms();

        return cameraRepository.findByActiveTrueOrderById().stream()
                .map(camera -> new CameraResponse(
                        camera.getId(),
                        camera.getName(),
                        liveAlarms.get(camera.getId()),                  // yoksa null = bilinmiyor
                        openAlerts.getOrDefault(camera.getId(), 0L)))   // yoksa 0
                .toList();
    }
}
