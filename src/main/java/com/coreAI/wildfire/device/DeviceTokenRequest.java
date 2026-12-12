package com.coreAI.wildfire.device;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** PUT ve DELETE /api/devices gövdesi: {"token": "FCM cihaz token'ı"} */
public record DeviceTokenRequest(
        @NotBlank @Size(max = 512) String token   // sütun VARCHAR(512)
) {
    @Override
    public String toString() {
        return "DeviceTokenRequest[token=***]";   // loglara tam token düşmesin
    }
}
