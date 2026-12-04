package bg.hristomanov.education.harness;

import java.util.Objects;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

/**
 * Offline model fixture exposing the tool-calling options contract.
 * ChatClient configures the registered callbacks using the model's options builder.
 * The generic ChatModel default is intentionally not tool-aware.
 */
record ToolAwareModel(ChatModel delegate) implements ChatModel {
    ToolAwareModel {
        Objects.requireNonNull(delegate);
    }

    @Override public ToolCallingChatOptions getOptions() {
        return ToolCallingChatOptions.builder().build();
    }

    @Override public ChatResponse call(Prompt prompt) {
        if (!(prompt.getOptions() instanceof ToolCallingChatOptions)) {
            throw new IllegalStateException("Tool-aware model received non-tool options");
        }
        return delegate.call(prompt);
    }
}
