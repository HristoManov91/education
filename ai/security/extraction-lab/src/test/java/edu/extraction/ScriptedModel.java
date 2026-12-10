package edu.extraction;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import java.util.*;
import java.util.function.Function;

/** An independently scripted local adapter; no network or provider dependency. */
final class ScriptedModel implements ChatModel {
    final List<ChatRequest> requests=new ArrayList<>();
    private final ArrayDeque<Function<ChatRequest,AiMessage>> responses=new ArrayDeque<>();

    ScriptedModel(String... text) {
        for(String value:text) responses.add(req->AiMessage.from(value));
    }
    ScriptedModel(Function<ChatRequest,AiMessage> response) {responses.add(response);}
    @Override public ChatResponse doChat(ChatRequest request) {
        requests.add(request);
        if(responses.isEmpty()) throw new AssertionError("unexpected scripted call");
        return ChatResponse.builder().aiMessage(responses.removeFirst().apply(request)).build();
    }
}
