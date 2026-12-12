package com.coreAI.wildfire.camera;

import com.coreAI.wildfire.stream.StreamRelayService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.util.List;

@RestController
@RequestMapping("/api/cameras")   // SecurityConfig'teki anyRequest().authenticated() → token ister
public class CameraController {

    private static final MediaType MJPEG =
            MediaType.parseMediaType("multipart/x-mixed-replace; boundary=" + StreamRelayService.BOUNDARY);

    private final CameraQueryService cameraQueryService;
    private final StreamRelayService streamRelayService;

    public CameraController(CameraQueryService cameraQueryService, StreamRelayService streamRelayService) {
        this.cameraQueryService = cameraQueryService;
        this.streamRelayService = streamRelayService;
    }

    // GET /api/cameras — sadece etkin kameralar, id sırasıyla (4 kamera: sayfalama gereksiz)
    @GetMapping
    public List<CameraResponse> list() {
        return cameraQueryService.list();
    }

    // GET /api/cameras/3/stream — canlı yayın (MJPEG). Controller hemen döner, kareleri ayrı thread yazar.
    @GetMapping("/{id}/stream")
    public ResponseEntity<StreamingResponseBody> stream(@PathVariable("id") int id, @AuthenticationPrincipal Jwt jwt) {
        StreamingResponseBody body = streamRelayService.open(id, jwt.getSubject());
        return ResponseEntity.ok()
                .contentType(MJPEG)
                .cacheControl(CacheControl.noStore())   // canlı görüntü önbelleğe alınmasın
                .header("X-Accel-Buffering", "no")      // 14. adımda önüne nginx gelirse kareleri biriktirmesin
                .body(body);
    }
}
