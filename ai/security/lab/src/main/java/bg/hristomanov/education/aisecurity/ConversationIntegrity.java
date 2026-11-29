package bg.hristomanov.education.aisecurity;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Integrity, not trust in message semantics or confidentiality. Keys stay outside storage. */
public final class ConversationIntegrity {
    public enum Role { USER, ASSISTANT, TOOL }
    public record Message(Role role, String text) {
        public Message { Objects.requireNonNull(role); Objects.requireNonNull(text); }
    }
    public record Snapshot(String tenant, String subject, String conversation, long revision,
                           List<Message> messages, String keyId, String macHex) {
        public Snapshot { messages = List.copyOf(messages); }
    }
    private final Map<String, SecretKey> keys;
    private final String activeKey;

    public ConversationIntegrity(Map<String, SecretKey> keys, String activeKey) {
        this.keys = Map.copyOf(keys);
        if (!keys.containsKey(activeKey)) throw new IllegalArgumentException("Missing active key");
        this.activeKey = activeKey;
    }
    public Snapshot sign(String tenant, String subject, String conversation, long revision,
                         List<Message> messages) {
        Objects.requireNonNull(tenant);
        Objects.requireNonNull(subject);
        Objects.requireNonNull(conversation);
        if (revision < 0) throw new IllegalArgumentException("Invalid revision");
        var unsigned = new Snapshot(tenant, subject, conversation, revision, messages, activeKey, "");
        return new Snapshot(tenant, subject, conversation, revision, unsigned.messages(), activeKey,
                HexFormat.of().formatHex(mac(unsigned, keys.get(activeKey))));
    }
    /** expectedRevision must be kept in an independently trusted freshness store. */
    public boolean verify(Snapshot stored, String tenant, String subject, String conversation,
                          long expectedRevision) {
        if (stored == null || tenant == null || subject == null || conversation == null
                || expectedRevision < 0 || !Objects.equals(tenant, stored.tenant())
                || !Objects.equals(subject, stored.subject())
                || !Objects.equals(conversation, stored.conversation())
                || expectedRevision != stored.revision() || stored.keyId() == null) return false;
        var key = keys.get(stored.keyId());
        if (key == null || stored.macHex() == null || stored.macHex().length() != 64) return false;
        try {
            return MessageDigest.isEqual(mac(stored, key), HexFormat.of().parseHex(stored.macHex()));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
    private static byte[] mac(Snapshot s, SecretKey key) {
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                field(out, "education-chat-v1");
                field(out, s.keyId());
                field(out, s.tenant());
                field(out, s.subject());
                field(out, s.conversation());
                out.writeLong(s.revision());
                out.writeInt(s.messages().size());
                for (var message : s.messages()) {
                    field(out, message.role().name());
                    field(out, message.text());
                }
            }
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return mac.doFinal(bytes.toByteArray());
        } catch (GeneralSecurityException | IOException ex) {
            throw new IllegalStateException("Integrity service unavailable", ex);
        }
    }
    private static void field(DataOutputStream out, String text) throws IOException {
        // Strict UTF-8 avoids replacement-character collisions for malformed UTF-16 strings.
        final java.nio.ByteBuffer encoded;
        try {
            encoded = StandardCharsets.UTF_8.newEncoder().encode(java.nio.CharBuffer.wrap(text));
        } catch (java.nio.charset.CharacterCodingException ex) {
            throw new IllegalArgumentException("Invalid Unicode", ex);
        }
        byte[] bytes = new byte[encoded.remaining()];
        encoded.get(bytes);
        out.writeInt(bytes.length);
        out.write(bytes);
    }
}
