package com.coreAI.wildfire.camera;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/cameras")   // SecurityConfig'teki anyRequest().authenticated() → token ister
public class CameraController {

    private final CameraQueryService cameraQueryService;

    public CameraController(CameraQueryService cameraQueryService) {
        this.cameraQueryService = cameraQueryService;
    }

    // GET /api/cameras — sadece etkin kameralar, id sırasıyla (4 kamera: sayfalama gereksiz)
    @GetMapping
    public List<CameraResponse> list() {
        return cameraQueryService.list();
    }
}
