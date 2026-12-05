package bg.hristomanov.education.cleanai.domain.negative;

import org.springframework.ai.chat.client.ChatClient;

/** Negative control only: never included in a production artifact. */
public final class FrameworkLeak {
    private final ChatClient client;
    public FrameworkLeak(ChatClient client) { this.client = client; }
    public ChatClient client() { return client; }
}
