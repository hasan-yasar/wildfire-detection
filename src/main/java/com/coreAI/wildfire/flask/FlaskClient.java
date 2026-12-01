package com.coreAI.wildfire.flask;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/** Ferit'in Flask modeline HTTP istekleri atan sınıf. */
@Component
public class FlaskClient {

    private final RestClient restClient;

    public FlaskClient(FlaskProperties props) {
        // Bağlantı 2 sn'de kurulamazsa vazgeç
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        // Bağlantı kuruldu ama cevap 3 sn'de gelmezse vazgeç
        factory.setReadTimeout(Duration.ofSeconds(3));

        this.restClient = RestClient.builder()
                .baseUrl(props.baseUrl())
                .requestFactory(factory)
                .build();
    }

    public FlaskStatusResponse fetchStatus() {
        return restClient.get()
                .uri("/api/status")
                .retrieve()
                .body(FlaskStatusResponse.class);
    }

    /** Kameranın o anki karesini JPEG olarak indirir. */
    public byte[] fetchSnapshot(int cameraId) {
        // Adresi kendimiz kuruyoruz; JSON'daki snapshot_url'i kullanmıyoruz (SSRF koruması)
        return restClient.get()
                .uri("/api/snapshot/{id}", cameraId)
                .retrieve()
                .body(byte[].class);
    }
}