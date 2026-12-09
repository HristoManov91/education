package edu.wif;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;

// Actual Spring AI 2.1 model builder; exact local route and trusted cache only.
public final class SpringKeylessModel {
    private SpringKeylessModel(){}
    public static OpenAiChatModel create(URI route,Federation.Cache cache){
        LocalHttp.requireLocal(route,"/v1/chat/completions");
        if(cache.binding.provider()!=Federation.Provider.OPENAI
            ||!cache.binding.resource().equals(route.toString()))
            throw new IllegalArgumentException("wrong model binding");
        String base=route.resolve("/v1").toString();
        return OpenAiChatModel.builder()
            .options(OpenAiChatOptions.builder().baseUrl(base).apiKey("")
                .model("fixture-model").maxRetries(0).timeout(Duration.ofSeconds(6)).build())
            .httpClientBuilderCustomizer(builder->builder.interceptor(chain->{
                    var req=chain.request();
                    if(!"POST".equals(req.method())||!route.toString().equals(req.url().toString()))
                        throw new IOException("model route denied");
                    Federation.Access access=cache.get();
                    var response=chain.proceed(req.newBuilder().removeHeader("x-api-key")
                        .header("Authorization","Bearer "+access.value()).build());
                    if(response.code()==401)cache.invalidate(access);
                    // Do not explicitly replay a billable request. The tagged underlying transport
                    // retains default redirect and connection recovery behavior; use only this trusted local fixture.
                    return response;
                }))
            .build();
    }
}
