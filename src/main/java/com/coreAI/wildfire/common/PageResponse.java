package com.coreAI.wildfire.common;

import org.springframework.data.domain.Page;
import java.util.List;

// Sayfalı listeler için sade ve sabit yapılı JSON.
// <T>: "herhangi bir tür" (generic). Bugün AlertResponse, yarın başka bir şey olabilir.
public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        boolean hasNext          // Uygulama "daha fazla yükle" butonunu buna göre gösterir
) {
    public static <T> PageResponse<T> from(Page<T> p) {
        return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(),
                p.getTotalElements(), p.hasNext());
    }
}