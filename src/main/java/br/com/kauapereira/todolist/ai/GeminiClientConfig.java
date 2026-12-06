package br.com.kauapereira.todolist.ai;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class GeminiClientConfig {

    @Bean
    RestClient geminiRestClient(GeminiProperties props) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(props.connectTimeout());
        requestFactory.setReadTimeout(props.readTimeout());

        return RestClient.builder()
                .requestFactory(requestFactory)
                .defaultHeader("x-goog-api-key", props.apiKey() == null ? "" : props.apiKey())
                .build();
    }

}
