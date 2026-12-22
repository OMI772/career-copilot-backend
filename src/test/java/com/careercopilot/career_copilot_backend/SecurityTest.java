package com.careercopilot.career_copilot_backend;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** With security on: no token -> 401, and one user can never read another user's data. */
@SpringBootTest(properties = {"copilot.security.enabled=true", "copilot.seed-demo-data=false"})
@AutoConfigureMockMvc
class SecurityTest {

    @MockitoBean
    JwtDecoder jwtDecoder;                       // jwt() below supplies tokens; no Cognito needed

    @Autowired
    MockMvc mvc;

    @Test
    void requestsWithoutATokenAreRejected() throws Exception {
        mvc.perform(get("/sessions")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthCheckIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void usersOnlySeeTheirOwnChats() throws Exception {
        String json = mvc.perform(post("/sessions").with(jwt().jwt(j -> j.subject("alice")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Alice's chat\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(json, "$.id");

        mvc.perform(get("/sessions/" + id).with(jwt().jwt(j -> j.subject("alice"))))
                .andExpect(status().isOk());
        mvc.perform(get("/sessions/" + id).with(jwt().jwt(j -> j.subject("bob"))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/sessions").with(jwt().jwt(j -> j.subject("bob"))))
                .andExpect(jsonPath("$.length()").value(0));
    }
}
