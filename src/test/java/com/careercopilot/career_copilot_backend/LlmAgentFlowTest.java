package com.careercopilot.career_copilot_backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careercopilot.career_copilot_backend.support.ScriptedModels;
import com.careercopilot.career_copilot_backend.support.SseEvents;
import com.careercopilot.career_copilot_backend.support.SseEvents.Event;
import com.jayway.jsonpath.JsonPath;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The LLM code path with scripted fake models: LLM router -> LangChain4j agent
 * -> @Tool call -> approval card -> streamed reply, all through real beans.
 */
@SpringBootTest(properties = {
        "copilot.ai.provider=gemini",
        "copilot.ai.api-key=not-used",
        "copilot.storage.upload-dir=target/test-uploads"})
@AutoConfigureMockMvc
class LlmAgentFlowTest {

    @TestBean
    ChatModel chatModel;

    @TestBean
    StreamingChatModel streamingChatModel;

    static ChatModel chatModel() {
        return new ScriptedModels.Chat();
    }

    static StreamingChatModel streamingChatModel() {
        return new ScriptedModels.Streaming();
    }

    @Autowired
    MockMvc mvc;

    @Test
    void applyAgentCallsItsToolAndAsksForApproval() throws Exception {
        List<Event> events = chat(createSession(), "Please apply to the platform role at Initech");

        Event routed = SseEvents.first(events, "agent_routed");
        assertThat(routed.data()).containsEntry("agent", "apply")
                .containsEntry("reason", "The user wants to apply to a job.");
        List<Event> tools = events.stream().filter(e -> "tool_call".equals(e.name())).toList();
        assertThat(tools).extracting(e -> e.data().get("status")).containsExactly("running", "success");
        assertThat(tools.getFirst().data()).containsEntry("name", "prepare_application");

        @SuppressWarnings("unchecked")
        Map<String, Object> preview = (Map<String, Object>) SseEvents.first(events, "approval_required")
                .data().get("preview");
        assertThat(preview).containsEntry("company", "Initech").containsEntry("match_score", 77);
        assertThat(preview.get("answers").toString()).contains("Visa sponsorship needed?");
        assertThat(SseEvents.names(events)).contains("token").last().isEqualTo("done");

        String approvalId = (String) SseEvents.first(events, "approval_required").data().get("approval_id");
        mvc.perform(post("/approvals/" + approvalId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"approve\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("approved"));
    }

    @Test
    void linkedInAgentPassesRecordListsToItsTool() throws Exception {
        List<Event> events = chat(createSession(), "Write a LinkedIn post about ETags");
        @SuppressWarnings("unchecked")
        Map<String, Object> preview = (Map<String, Object>) SseEvents.first(events, "approval_required")
                .data().get("preview");
        assertThat(preview).containsEntry("pdf_title", "ETags in practice").containsEntry("pdf_pages", 1);
        assertThat(preview.get("hashtags")).isEqualTo(List.of("#webdev", "#http"));
    }

    @Test
    void routerFallsBackToKeywordsWhenTheModelFails() throws Exception {
        List<Event> events = chat(createSession(), "explode: start a mock interview");
        assertThat(SseEvents.first(events, "agent_routed").data()).containsEntry("agent", "interview");
        assertThat(SseEvents.names(events)).last().isEqualTo("done");
    }

    private String createSession() throws Exception {
        String json = mvc.perform(post("/sessions").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private List<Event> chat(String sessionId, String text) throws Exception {
        MvcResult result = mvc.perform(post("/sessions/" + sessionId + "/messages")
                        .accept(MediaType.TEXT_EVENT_STREAM).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"" + text + "\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        result.getAsyncResult(30_000);
        return SseEvents.parse(result.getResponse().getContentAsString());
    }
}
