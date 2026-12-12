package com.coreAI.wildfire.stream;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * StreamingResponseBody gövdeleri ayrı bir thread'de çalışır. Spring varsayılan olarak bunun için
 * "applicationTaskExecutor" havuzunu kullanır: 8 thread + sınırsız kuyruk. Bu iki soruna yol açardı:
 *  1) 9. yayın kuyrukta sonsuza kadar beklerdi;
 *  2) @Async bildirim gönderimi de aynı havuzu kullanıyor: açık yayınlar push bildirimlerini bekletirdi!
 * Bu yüzden yayınlara kendi havuzunu veriyoruz. Ayrıca Tomcat'in 30 sn'lik asenkron süre sınırını uzatıyoruz.
 */
@Configuration
public class StreamAsyncConfig implements WebMvcConfigurer, DisposableBean {

    private final ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    private final StreamProperties props;

    public StreamAsyncConfig(StreamProperties props) {
        this.props = props;
        // Bean olarak kaydetmiyoruz: kaydetseydik Spring Boot kendi applicationTaskExecutor'ını
        // oluşturmaktan vazgeçebilir ve @Async bu havuza kayabilirdi. Yaşam döngüsünü kendimiz yönetiyoruz.
        int threads = props.maxViewers() + 2;           // izleyici sınırı zaten StreamRelayService'te
        executor.setCorePoolSize(threads);
        executor.setMaxPoolSize(threads);
        executor.setQueueCapacity(0);                   // kuyruk yok: bekletmek yerine reddet
        executor.setAllowCoreThreadTimeOut(true);       // yayın yokken thread'ler kapanır
        executor.setThreadNamePrefix("stream-");
        executor.initialize();
    }

    @Override
    public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
        configurer.setTaskExecutor(executor);
        // Yayın kendini maxDuration'da bitiriyor; bu sadece güvenlik ağı (son kare beklemesi + pay)
        configurer.setDefaultTimeout(props.maxDuration().plus(props.readTimeout()).plusSeconds(30).toMillis());
    }

    @Override
    public void destroy() {
        executor.shutdown();
    }
}
