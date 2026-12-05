package bg.hristomanov.education.adp;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.skills.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkillsDisclosureTest {
    public interface Assistant {String chat(String message);}
    static Skills skills(){return Skills.from(ClassPathSkillLoader.loadSkill("skills/fixture-review"));}
    static ChatResponse call(String id,String name,String args){
        return ChatResponse.builder().aiMessage(AiMessage.from(ToolExecutionRequest.builder().id(id).name(name).arguments(args).build())).build();
    }
    static ChatResponse text(String answer){return ChatResponse.builder().aiMessage(AiMessage.from(answer)).build();}
    static String context(ChatRequest r){return r.messages().stream().map(Object::toString).reduce("",String::concat);}
    static Assistant assistant(Skills skills,ChatModel model){
        return AiServices.builder(Assistant.class).chatModel(model)
            .systemMessage("Available skills: "+skills.formatAvailableSkills()).toolProvider(skills.toolProvider()).build();
    }
    @Test void actualClasspathSkillProgressivelyDisclosesBodyThenResource(){
        var skills=skills();var calls=new AtomicInteger();
        var a=assistant(skills,new ChatModel(){@Override public ChatResponse doChat(ChatRequest r){
            String c=context(r);
            return switch(calls.incrementAndGet()){
                case 1->{assertTrue(c.contains("fixture-review"));assertFalse(c.contains("BODY_MARKER"));assertFalse(c.contains("REFERENCE_MARKER"));
                    yield call("activate","activate_skill","{\"skill_name\":\"fixture-review\"}");}
                case 2->{assertTrue(c.contains("BODY_MARKER"));assertFalse(c.contains("REFERENCE_MARKER"));
                    yield call("ref","read_skill_resource","{\"skill_name\":\"fixture-review\",\"relative_path\":\"references/check.md\"}");}
                case 3->{assertTrue(c.contains("REFERENCE_MARKER"));assertFalse(c.contains("SCRIPT_MARKER"));yield text("reviewed");}
                default->throw new AssertionError("Unexpected loop");
            };
        }});
        assertEquals("reviewed",a.chat("review fixture"));assertEquals(3,calls.get());
    }
    @Test void newServiceTurnStartsWithMetadataOnly(){
        var a=assistant(skills(),new ChatModel(){@Override public ChatResponse doChat(ChatRequest r){
            assertFalse(context(r).contains("BODY_MARKER"));assertFalse(context(r).contains("REFERENCE_MARKER"));return text("no activation");
        }});
        assertEquals("no activation",a.chat("ordinary question"));assertEquals("no activation",a.chat("another question"));
    }
    @Test void traversalAndScriptAreNotPreloadedResources(){
        var skill=ClassPathSkillLoader.loadSkill("skills/fixture-review");
        assertTrue(skill.resources().stream().anyMatch(r->r.relativePath().equals("references/check.md")));
        assertFalse(skill.resources().stream().anyMatch(r->r.relativePath().contains("scripts")||r.relativePath().contains("..")));
        var calls=new AtomicInteger();
        var a=assistant(Skills.from(skill),new ChatModel(){@Override public ChatResponse doChat(ChatRequest r){
            int n=calls.incrementAndGet();
            if(n==1)return call("bad","read_skill_resource","{\"skill_name\":\"fixture-review\",\"relative_path\":\"../private.txt\"}");
            assertFalse(context(r).contains("PRIVATE_MARKER"));
            assertTrue(r.messages().stream().anyMatch(ToolExecutionResultMessage.class::isInstance));
            return text("not disclosed");
        }});
        assertEquals("not disclosed",a.chat("fixture negative"));assertEquals(2,calls.get());
    }
}
