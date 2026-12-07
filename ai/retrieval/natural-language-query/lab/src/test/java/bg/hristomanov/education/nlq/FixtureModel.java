package bg.hristomanov.education.nlq;

import java.util.*;
import java.time.*;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.*;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.nlq.Extractor.*;
import static bg.hristomanov.education.nlq.SearchSession.*;

final class FixtureModel implements ChatModel {
    static final Actor ALICE=new Actor("tenant-a","alice"),BOB=new Actor("tenant-a","bob"),OTHER=new Actor("tenant-b","alice");
    static final Extractor EXTRACTOR=new Extractor(Clock.fixed(Instant.parse("2026-12-07T10:00:00Z"),ZoneOffset.UTC),ZoneId.of("Europe/Sofia"));
    final Arm arm;final String raw;int calls;String schema;
    FixtureModel(Arm arm,String raw){this.arm=arm;this.raw=raw;}
    @Override public ChatResponse call(Prompt p){
        assertEquals(1,++calls);var system=p.getSystemMessage().getText();
        assertTrue(system.contains("2026-12-07"));assertFalse(system.contains("tenant-a"));assertFalse(system.contains("Alpha% Labs"));
        AssistantMessage message;
        if(arm==Arm.STRUCTURED){
            assertInstanceOf(StructuredOutputChatOptions.class,p.getOptions());
            schema=((StructuredOutputChatOptions)p.getOptions()).getOutputSchema();
            assertNotNull(schema);assertTrue(schema.contains("groups"));message=new AssistantMessage(raw);
        }else{
            var options=(ToolCallingChatOptions)p.getOptions();var callbacks=options.getToolCallbacks();assertEquals(1,callbacks.size());
            var cb=callbacks.getFirst();assertEquals(toolName(arm),cb.getToolDefinition().name());assertTrue(cb.getToolMetadata().returnDirect());
            schema=cb.getToolDefinition().inputSchema();assertFalse(schema.contains("\"actor\""));assertFalse(schema.contains("\"tenant\""));
            message=tool(toolName(arm),raw);
        }
        return response(message);
    }
    static AssistantMessage tool(String name,String raw){
        return AssistantMessage.builder().content("").toolCalls(List.of(new AssistantMessage.ToolCall("fixture-1","function",name,raw))).build();
    }
    static ChatResponse response(AssistantMessage message){
        return ChatResponse.builder().generations(List.of(new Generation(message)))
            .metadata(ChatResponseMetadata.builder().usage(new DefaultUsage(20,5)).build()).build();
    }
}
