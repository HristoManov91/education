package bg.hristomanov.education.cleanai.adapterai;

import bg.hristomanov.education.cleanai.application.RecipeDocument;
import bg.hristomanov.education.cleanai.domain.Recipe;
import bg.hristomanov.education.cleanai.port.out.RecipeExtractionPort;
import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.data.message.TextContent;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import java.util.Base64;
import java.util.Objects;

/** Real LangChain4j core 1.22.0 API. The business-facing port stays unchanged. */
public final class LangChainRecipeExtractor implements RecipeExtractionPort {
    private final ChatModel model;

    public LangChainRecipeExtractor(ChatModel model) { this.model = Objects.requireNonNull(model); }

    @Override public Recipe extract(RecipeDocument document) {
        PngInput.validate(document);
        try {
            UserMessage user = UserMessage.from(TextContent.from(RecipeJson.INSTRUCTION),
                    ImageContent.from(Base64.getEncoder().encodeToString(document.bytes()), document.mimeType()));
            ChatResponse response = model.chat(user);
            if (response == null || response.aiMessage() == null ||
                    response.aiMessage().hasToolExecutionRequests()) throw new ExtractionFailed();
            return RecipeJson.decode(response.aiMessage().text());
        } catch (RuntimeException unavailableOrInvalid) {
            throw new ExtractionFailed();
        }
    }
}
