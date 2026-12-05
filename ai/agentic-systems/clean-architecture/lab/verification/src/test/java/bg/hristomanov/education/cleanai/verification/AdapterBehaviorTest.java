package bg.hristomanov.education.cleanai.verification;

import bg.hristomanov.education.cleanai.adapterai.LangChainRecipeExtractor;
import bg.hristomanov.education.cleanai.adapterai.SpringAiRecipeExtractor;
import bg.hristomanov.education.cleanai.application.ImportRecipeUseCase;
import bg.hristomanov.education.cleanai.application.RecipeDocument;
import bg.hristomanov.education.cleanai.domain.Recipe;
import bg.hristomanov.education.cleanai.port.out.RecipeExtractionPort;
import bg.hristomanov.education.cleanai.port.out.RecipeExtractionPort.ExtractionFailed;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.model.chat.request.ChatRequest;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.GuardrailRefusal;
import static bg.hristomanov.education.cleanai.verification.RecipeFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class AdapterBehaviorTest {
    private RecipeExtractionPort spring(RecipeDocument expected, String answer, AtomicInteger calls) {
        ChatModel model = prompt -> {
            calls.incrementAndGet();
            UserMessage user = prompt.getUserMessage();
            assertEquals(1, user.getMedia().size());
            assertEquals("image/png", user.getMedia().getFirst().getMimeType().toString());
            assertArrayEquals(expected.bytes(), user.getMedia().getFirst().getDataAsByteArray());
            assertTrue(user.getText().contains("visible recipe"));
            return new ChatResponse(List.of(new Generation(new AssistantMessage(answer))));
        };
        return new SpringAiRecipeExtractor(ChatClient.create(model));
    }

    private RecipeExtractionPort langchain(RecipeDocument expected, String answer, AtomicInteger calls) {
        dev.langchain4j.model.chat.ChatModel model = new dev.langchain4j.model.chat.ChatModel() {
            @Override public dev.langchain4j.model.chat.response.ChatResponse doChat(ChatRequest request) {
                calls.incrementAndGet();
                dev.langchain4j.data.message.UserMessage user = assertInstanceOf(
                        dev.langchain4j.data.message.UserMessage.class, request.messages().getLast());
                List<ImageContent> images = user.contents().stream().filter(ImageContent.class::isInstance)
                        .map(ImageContent.class::cast).toList();
                assertEquals(1, images.size());
                assertEquals("image/png", images.getFirst().image().mimeType());
                assertArrayEquals(expected.bytes(), Base64.getDecoder().decode(images.getFirst().image().base64Data()));
                return dev.langchain4j.model.chat.response.ChatResponse.builder()
                        .aiMessage(AiMessage.from(answer)).build();
            }
        };
        return new LangChainRecipeExtractor(model);
    }

    private List<RecipeExtractionPort> adapters(RecipeDocument input, String answer, AtomicInteger calls) {
        return List.of(spring(input, answer, calls), langchain(input, answer, calls));
    }

    private void verify(Recipe expected, RecipeDocument input, RecipeExtractionPort extractor) {
        // Expected domain value is independent of the model response and adapter implementation.
        assertEquals(expected, new ImportRecipeUseCase(extractor).preview(input));
    }

    @Test void actualSpringAiAndLangChain4jMediaApisSatisfySameGoldenContracts() {
        AtomicInteger calls = new AtomicInteger();
        RecipeDocument pasta = image("Tomato pasta | pasta, tomato | Boil pasta. Add tomato.");
        RecipeDocument pizza = image("Tomato pizza | dough, tomato | Bake.");
        for (RecipeExtractionPort port : adapters(pasta, PASTA_JSON, calls)) verify(PASTA, pasta, port);
        for (RecipeExtractionPort port : adapters(pizza, PIZZA_JSON, calls)) verify(PIZZA, pizza, port);
        assertEquals(4, calls.get());
    }

    @Test void schemaCompatibleButChangedModelBehaviorFailsIndependentContract() {
        RecipeDocument input = image("Tomato pasta | pasta, tomato | Boil pasta. Add tomato.");
        String drifted = PASTA_JSON.replace("\"pasta\",\"tomato\"", "\"pasta\",\"cheese\"");
        AtomicInteger calls = new AtomicInteger();
        for (RecipeExtractionPort port : adapters(input, drifted, calls)) {
            // Valid JSON and valid Recipe do not establish faithful extraction.
            Recipe actual = new ImportRecipeUseCase(port).preview(input);
            assertEquals(List.of("pasta", "cheese"), actual.ingredients());
            assertThrows(AssertionError.class, () -> assertEquals(PASTA, actual));
        }
        assertEquals(2, calls.get());
    }

    @Test void unknownExtraDuplicateAndMissingFieldsAreRejectedAcrossBothFrameworks() {
        RecipeDocument input = image("fixture");
        List<String> bad = List.of(
                "{\"title\":\"Pasta\",\"kind\":\"UNKNOWN\",\"ingredients\":[\"tomato\"],\"directions\":\"Mix\"}",
                PASTA_JSON.replace("\"directions\":", "\"extra\":1,\"directions\":"),
                PASTA_JSON.replace("\"title\":", "\"title\":\"Different\",\"title\":"),
                "{\"title\":\"Pasta\",\"kind\":\"PASTA\",\"ingredients\":[\"tomato\"]}",
                PASTA_JSON + "{}");
        AtomicInteger calls = new AtomicInteger();
        for (String value : bad) for (RecipeExtractionPort port : adapters(input, value, calls))
            assertThrows(ExtractionFailed.class, () -> port.extract(input));
        assertEquals(10, calls.get());
    }

    @Test void nonStringIngredientAndOversizedOutputAreNotCoercedOrAccepted() {
        RecipeDocument input = image("fixture");
        AtomicInteger calls = new AtomicInteger();
        for (String value : List.of(PASTA_JSON.replace("\"pasta\",\"tomato\"", "123,\"tomato\""),
                "x".repeat(8193), "not json")) {
            for (RecipeExtractionPort port : adapters(input, value, calls))
                assertThrows(ExtractionFailed.class, () -> port.extract(input));
        }
        assertEquals(6, calls.get());
    }

    @Test void businessPolicyRejectsWellFormedModelOutputAcrossBothFrameworks() {
        RecipeDocument input = image("fixture");
        AtomicInteger calls = new AtomicInteger();
        String forbidden = PIZZA_JSON.replace("\"dough\",\"tomato\"", "\"dough\",\" PINEAPPLE \"");
        for (RecipeExtractionPort port : adapters(input, forbidden, calls))
            assertThrows(ExtractionFailed.class, () -> port.extract(input));
        assertEquals(2, calls.get());
    }

    @Test void invalidPngAndExcessiveDimensionsAreRejectedBeforeModelInvocation() {
        AtomicInteger calls = new AtomicInteger();
        for (RecipeDocument invalid : List.of(new RecipeDocument(new byte[]{1, 2, 3}, "image/png"),
                png(2049, 1, "too wide"))) {
            for (RecipeExtractionPort port : adapters(invalid, PASTA_JSON, calls))
                assertThrows(ExtractionFailed.class, () -> port.extract(invalid));
        }
        assertEquals(0, calls.get());
    }

    @Test void refusalAndProviderExceptionAreSanitizedWithoutAutomaticRetry() {
        RecipeDocument input = image("fixture");
        AtomicInteger calls = new AtomicInteger();
        SpringAiRecipeExtractor refused = new SpringAiRecipeExtractor(ChatClient.create(prompt -> {
            calls.incrementAndGet();
            return new ChatResponse(List.of(GuardrailRefusal.generation("PRIVATE-FIXTURE")));
        }));
        LangChainRecipeExtractor failed = new LangChainRecipeExtractor(new dev.langchain4j.model.chat.ChatModel() {
            @Override public dev.langchain4j.model.chat.response.ChatResponse doChat(ChatRequest request) {
                calls.incrementAndGet();
                throw new IllegalStateException("PRIVATE-FIXTURE");
            }
        });
        for (RecipeExtractionPort port : List.of(refused, failed)) {
            ExtractionFailed exception = assertThrows(ExtractionFailed.class, () -> port.extract(input));
            assertEquals("Recipe extraction unavailable or invalid", exception.getMessage());
            assertNull(exception.getCause());
        }
        assertEquals(2, calls.get());
    }
}
