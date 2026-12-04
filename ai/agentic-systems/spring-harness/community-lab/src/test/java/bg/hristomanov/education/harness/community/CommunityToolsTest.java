package bg.hristomanov.education.harness.community;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;
import org.springaicommunity.agent.tools.AskUserQuestionTool;
import org.springaicommunity.agent.tools.AskUserQuestionTool.Question;
import org.springaicommunity.agent.tools.AskUserQuestionTool.Question.Option;
import org.springaicommunity.agent.tools.AutoMemoryTools;
import org.springaicommunity.agent.tools.SkillsTool;
import org.springaicommunity.agent.tools.TodoWriteTool;
import org.springaicommunity.agent.tools.TodoWriteTool.Todos;
import org.springaicommunity.agent.tools.TodoWriteTool.Todos.TodoItem;
import org.springaicommunity.agent.tools.TodoWriteTool.Todos.Status;
import static org.junit.jupiter.api.Assertions.*;

class CommunityToolsTest {
    @TempDir Path temp;

    @Test void actualSkillsToolDisclosesBodyOnlyOnActivation() {
        ToolCallback skill = SkillsTool.builder().addSkill("quote-fixture", "Read fixture prices",
                "PRIVATE-BODY-MARKER: validate the catalog price").build();
        assertTrue(skill.getToolDefinition().description().contains("quote-fixture"));
        assertFalse(skill.getToolDefinition().description().contains("PRIVATE-BODY-MARKER"));
        assertTrue(skill.call("{\"command\":\"quote-fixture\"}").contains("PRIVATE-BODY-MARKER"));
        assertTrue(skill.call("{\"command\":\"unregistered\"}").contains("Skill not found"));
    }

    @Test void actualTodoToolPublishesValidStructuredProgress() {
        AtomicReference<Todos> received = new AtomicReference<>();
        TodoWriteTool tool = TodoWriteTool.builder().todoEventHandler(received::set).build();
        List<TodoItem> items = List.of(new TodoItem("Inspect fixture", Status.completed, "Inspecting fixture"),
                new TodoItem("Check amount", Status.in_progress, "Checking amount"));
        tool.todoWrite(items);
        assertEquals(items, received.get().todos());
    }

    @Test void invalidTwoInProgressTasksNeverReachEventHandler() {
        AtomicInteger events = new AtomicInteger();
        TodoWriteTool tool = TodoWriteTool.builder().todoEventHandler(todos -> events.incrementAndGet()).build();
        assertThrows(IllegalArgumentException.class, () -> tool.todoWrite(List.of(
                new TodoItem("Read", Status.in_progress, "Reading"),
                new TodoItem("Verify", Status.in_progress, "Verifying"))));
        assertEquals(0, events.get());
    }

    @Test void askUserQuestionUsesRegisteredHandlerNotModelSuppliedAnswers() {
        AtomicInteger questionsSeen = new AtomicInteger();
        Question question = new Question("Which currency?", "Currency",
                List.of(new Option("EUR", "Euros"), new Option("USD", "US dollars")), false);
        AskUserQuestionTool tool = AskUserQuestionTool.builder().questionHandler(questions -> {
            questionsSeen.incrementAndGet();
            assertEquals(List.of(question), questions);
            return Map.of(question.question(), "EUR");
        }).build();
        String result = tool.askUserQuestion(List.of(question), Map.of(question.question(), "USD"));
        assertTrue(result.contains("EUR"));
        assertFalse(result.contains("USD"));
        assertEquals(1, questionsSeen.get());
    }

    @Test void actualFileMemorySurvivesFreshInstanceAndSeparateRootsDoNotShareFacts() throws Exception {
        Path first = Files.createDirectory(temp.resolve("tenant-a"));
        Path second = Files.createDirectory(temp.resolve("tenant-b"));
        AutoMemoryTools a = AutoMemoryTools.builder().memoriesDir(first).build();
        String memory = "---\nname: Fixture\ndescription: Sample fact\ntype: project\n---\nP1 marker 149\n";
        assertTrue(a.memoryCreate("project_fixture.md", memory).contains("Successfully created"));
        AutoMemoryTools restarted = AutoMemoryTools.builder().memoriesDir(first).build();
        assertTrue(restarted.memoryView("project_fixture.md", null).contains("P1 marker 149"));
        assertFalse(AutoMemoryTools.builder().memoriesDir(second).build()
                .memoryView("project_fixture.md", null).contains("P1 marker 149"));
        assertTrue(restarted.memoryCreate("project_fixture.md", "replacement").contains("Error"));
        assertEquals(memory, Files.readString(first.resolve("project_fixture.md")));
    }

    @Test void actualMemoryRejectsParentTraversalAndAmbiguousReplacement() throws Exception {
        Path root = Files.createDirectory(temp.resolve("memory"));
        AutoMemoryTools tool = AutoMemoryTools.builder().memoriesDir(root).build();
        Path outside = temp.resolve("outside.md");
        Files.writeString(outside, "fixture sentinel");
        assertTrue(tool.memoryCreate("../outside.md", "different").contains("Error"));
        assertFalse(tool.memoryView("../outside.md", null).contains("fixture sentinel"));
        assertEquals("fixture sentinel", Files.readString(outside));
        tool.memoryCreate("feedback.md", "same same");
        assertTrue(tool.memoryStrReplace("feedback.md", "same", "other").contains("Error"));
        assertEquals("same same", Files.readString(root.resolve("feedback.md")));
    }
}
