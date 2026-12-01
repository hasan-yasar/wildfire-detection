package com.coreAI.wildfire.alert;

import java.time.Instant;

// Ana ekrandaki durum kartı: aktif alarm sayısı, son 24 saat, en son alarmın zamanı
public record AlertSummary(long newCount, long last24hCount, Instant lastAlertAt) {}