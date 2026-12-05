package bg.hristomanov.education.cleanai.adapterai;

import bg.hristomanov.education.cleanai.application.RecipeDocument;
import bg.hristomanov.education.cleanai.domain.Recipe;
import bg.hristomanov.education.cleanai.port.out.RecipeExtractionPort;
import java.util.Objects;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.GuardrailRefusal;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.util.MimeTypeUtils;

/** Real Spring AI 2.1 API, with an injected model/client. No provider SDK in the core. */
public final class SpringAiRecipeExtractor implements RecipeExtractionPort {
    private final ChatClient client;

    public SpringAiRecipeExtractor(ChatClient client) { this.client = Objects.requireNonNull(client); }

    @Override public Recipe extract(RecipeDocument document) {
        PngInput.validate(document);
        try {
            UserMessage user = UserMessage.builder().text(RecipeJson.INSTRUCTION)
                    .media(Media.builder().mimeType(MimeTypeUtils.IMAGE_PNG).data(document.bytes()).build())
                    .build();
            ChatResponse response = client.prompt(new Prompt(user)).call().chatResponse();
            if (response == null || response.hasToolCalls() || GuardrailRefusal.isRefusal(response)
                    || response.getResult() == null) throw new ExtractionFailed();
            return RecipeJson.decode(response.getResult().getOutput().getText());
        } catch (RuntimeException unavailableOrInvalid) {
            throw new ExtractionFailed();
        }
    }
}
