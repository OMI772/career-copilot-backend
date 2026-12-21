package com.careercopilot.career_copilot_backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careercopilot.career_copilot_backend.support.SseEvents;
import com.careercopilot.career_copilot_backend.support.SseEvents.Event;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * End-to-end API tests in stub mode (no LLM): the same HTTP calls the
 * frontend makes, against the real Spring context with in-memory storage.
 */
@SpringBootTest(properties = "copilot.storage.upload-dir=target/test-uploads")
@AutoConfigureMockMvc
class ApiFlowTest {

    @Autowired
    MockMvc mvc;

    // ------------------------------------------------------------- sessions

    @Test
    void sessionCrudUsesSnakeCaseAndDetailErrors() throws Exception {
        String id = createSession("My chat");
        mvc.perform(get("/sessions/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("My chat"))
                .andExpect(jsonPath("$.created_at").exists())
                .andExpect(jsonPath("$.messages", hasSize(0)));
        mvc.perform(patch("/sessions/" + id).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Renamed\"}"))
                .andExpect(jsonPath("$.title").value("Renamed"));
        mvc.perform(delete("/sessions/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/sessions/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Session " + id + " not found"));
    }

    @Test
    void unknownSessionOnStreamingEndpointIsJson404() throws Exception {
        mvc.perform(post("/sessions/nope/messages").accept(MediaType.TEXT_EVENT_STREAM)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hi\"}"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.detail").value("Session nope not found"));
    }

    @Test
    void emptyMessageIs400() throws Exception {
        String id = createSession(null);
        mvc.perform(post("/sessions/" + id + "/messages").accept(MediaType.TEXT_EVENT_STREAM)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("text or attachment_ids is required"));
    }

    @Test
    void corsPreflightFromViteIsAllowed() throws Exception {
        mvc.perform(options("/sessions")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    // --------------------------------------------------------- applications

    @Test
    void seededApplicationsAndStatusMachine() throws Exception {
        mvc.perform(get("/applications/app_4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company").value("Atlassian"))
                .andExpect(jsonPath("$.match_score").value(91))
                .andExpect(jsonPath("$.applied_at").exists());
        mvc.perform(get("/applications").param("status", "offer"))
                .andExpect(jsonPath("$[*].company").value(org.hamcrest.Matchers.hasItem("Atlassian")));
        mvc.perform(get("/applications").param("status", "maybe")).andExpect(status().isBadRequest());

        // rejected -> interviewing is not a legal move
        mvc.perform(patch("/applications/app_3").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"interviewing\"}"))
                .andExpect(status().isConflict());
    }

    // -------------------------------------------------------------- uploads

    @Test
    void uploadAndDownload() throws Exception {
        String id = upload("resume", "cv.txt", "text/plain", "Java Spring Boot AWS developer");
        mvc.perform(get("/uploads/" + id))
                .andExpect(jsonPath("$.filename").value("cv.txt"))
                .andExpect(jsonPath("$.url").value("http://localhost:8000/uploads/" + id + "/content"));
        mvc.perform(get("/uploads/" + id + "/content"))
                .andExpect(status().isOk())
                .andExpect(content().string("Java Spring Boot AWS developer"));
        mvc.perform(multipart("/uploads").file(new MockMultipartFile("file", "x.exe", "application/x-msdownload",
                        new byte[]{1})).param("kind", "resume"))
                .andExpect(status().isBadRequest());
    }

    // ----------------------------------------------------------------- chat

    @Test
    void helpReplyStreamsAndIsSaved() throws Exception {
        String id = createSession(null);
        List<Event> events = chat(id, Map.of("text", "hello there"));
        assertThat(SseEvents.names(events)).contains("token").last().isEqualTo("done");
        mvc.perform(get("/sessions/" + id))
                .andExpect(jsonPath("$.title").value("hello there"))
                .andExpect(jsonPath("$.messages", hasSize(2)))
                .andExpect(jsonPath("$.messages[1].role").value("assistant"));
    }

    @Test
    void applyFlowGoesThroughTheApprovalGate() throws Exception {
        String id = createSession(null);
        List<Event> events = chat(id, Map.of("text", "Please apply to Backend Engineer at Globex"));
        assertThat(SseEvents.names(events)).startsWith("agent_routed")
                .contains("tool_call", "token", "approval_required").endsWith("done");
        Event approval = SseEvents.first(events, "approval_required");
        String approvalId = (String) approval.data().get("approval_id");
        @SuppressWarnings("unchecked")
        Map<String, Object> preview = (Map<String, Object>) approval.data().get("preview");
        assertThat(preview).containsEntry("company", "Globex").containsEntry("role", "Backend Engineer");

        // Tracked as pending, not submitted.
        String apps = mvc.perform(get("/applications").param("status", "pending_approval"))
                .andReturn().getResponse().getContentAsString();
        assertThat(apps).contains("Globex");

        // Bad decision -> 400, approve with edits + idempotency key -> 200.
        mvc.perform(post("/approvals/" + approvalId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"decision\":\"maybe\"}")).andExpect(status().isBadRequest());
        String body = "{\"decision\":\"approve\",\"edits\":{\"cover_letter\":\"Edited letter\"}}";
        mvc.perform(post("/approvals/" + approvalId).header("Idempotency-Key", "k1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("approved"))
                .andExpect(jsonPath("$.message.agent").value("apply"));

        // A retry with the same key gets the same answer; a new decision gets 409.
        mvc.perform(post("/approvals/" + approvalId).header("Idempotency-Key", "k1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mvc.perform(post("/approvals/" + approvalId).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());

        String submitted = mvc.perform(get("/applications").param("status", "submitted"))
                .andReturn().getResponse().getContentAsString();
        assertThat(submitted).contains("Globex");
        mvc.perform(get("/sessions/" + id))
                .andExpect(jsonPath("$.messages", hasSize(3)))
                .andExpect(jsonPath("$.messages[1].approval.status").value("approved"))
                .andExpect(jsonPath("$.messages[1].approval.preview.cover_letter").value("Edited letter"));
    }

    @Test
    void linkedInFlowBuildsARealPdf() throws Exception {
        String id = createSession(null);
        List<Event> events = chat(id, Map.of("text", "Draft a LinkedIn post about what I learned"));
        @SuppressWarnings("unchecked")
        Map<String, Object> preview = (Map<String, Object>) SseEvents.first(events, "approval_required")
                .data().get("preview");
        assertThat(preview.get("pdf_pages")).isEqualTo(1);
        String uploadId = (String) preview.get("pdf_upload_id");
        mvc.perform(get("/uploads/" + uploadId + "/content"))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        String approvalId = (String) SseEvents.first(events, "approval_required").data().get("approval_id");
        mvc.perform(post("/approvals/" + approvalId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"approve\",\"edits\":{\"post_text\":\"Email me at a@b.com\"}}"))
                .andExpect(status().isBadRequest());                // edited text fails the guardrails
        mvc.perform(post("/approvals/" + approvalId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"approve\"}"))
                .andExpect(status().isOk())                         // reopened, so it can be approved
                .andExpect(jsonPath("$.message.tool_calls[0].name").value("publish_linkedin_post"));
    }

    @Test
    void mockInterviewIsScoredAndSaved() throws Exception {
        String id = createSession(null);
        chat(id, Map.of("text", "Start a mock interview"));
        chat(id, Map.of("text", "I would cache with stale-while-revalidate because users see data at once, "
                + "and poll every 10 seconds with ETags so most responses are a cheap 304."));
        chat(id, Map.of("text", "I disagreed about a rewrite, wrote a one-page proposal and we shipped in 3 weeks."));
        List<Event> last = chat(id, Map.of("text", "Use a hash set; walk the string once, so it is O(n)."));
        assertThat(SseEvents.names(last)).endsWith("done");

        String interviews = mvc.perform(get("/interview/sessions")).andReturn().getResponse().getContentAsString();
        assertThat(interviews).contains("Mock interview");
    }

    @Test
    void resumeAgentReadsTheUploadedFiles() throws Exception {
        String resume = upload("resume", "cv.txt", "text/plain", "Senior engineer: Java, Spring Boot, AWS, Docker.");
        String jd = upload("jd", "jd.txt", "text/plain", "We need Java, Kubernetes, AWS and Kafka.");
        String id = createSession(null);
        List<Event> events = chat(id, Map.of("text", "Tailor my resume", "attachment_ids", List.of(resume, jd)));
        String reply = events.stream().filter(e -> "token".equals(e.name()))
                .map(e -> (String) e.data().get("text")).reduce("", String::concat);
        assertThat(reply).contains("50/100").contains("Kubernetes, Kafka");
    }

    // -------------------------------------------------------------- helpers

    private String createSession(String title) throws Exception {
        String json = mvc.perform(post("/sessions").contentType(MediaType.APPLICATION_JSON)
                        .content(title == null ? "{}" : "{\"title\":\"" + title + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private String upload(String kind, String name, String type, String text) throws Exception {
        String json = mvc.perform(multipart("/uploads")
                        .file(new MockMultipartFile("file", name, type, text.getBytes()))
                        .param("kind", kind))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private List<Event> chat(String sessionId, Map<String, Object> body) throws Exception {
        String json = new tools.jackson.databind.json.JsonMapper().writeValueAsString(body);
        MvcResult result = mvc.perform(post("/sessions/" + sessionId + "/messages")
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(request().asyncStarted())
                .andReturn();
        result.getAsyncResult(30_000);                      // wait until the turn completes the stream
        return SseEvents.parse(result.getResponse().getContentAsString());
    }
}
