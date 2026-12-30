package io.github.bandirajesh.servicepulse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ServiceApiTest {
    @Autowired MockMvc mvc;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper json;
    @Test void registerHeartbeatAndRead() throws Exception {
        String response = mvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"api-test\",\"timeoutSeconds\":30}"))
                .andExpect(status().isCreated()).andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.state").value("UP")).andReturn().getResponse().getContentAsString();
        String id = json.readTree(response).get("id").asText();
        mvc.perform(post("/api/v1/services/{id}/heartbeats", id)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/services/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("api-test"));
        mvc.perform(get("/api/v1/services")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/incidents")).andExpect(status().isOk());
    }
    @Test void rejectsInvalidInput() throws Exception {
        mvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\" \",\"timeoutSeconds\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/services/not-a-uuid")).andExpect(status().isBadRequest());
    }
    @Test void rejectsFractionalTimeoutWithoutRegisteringTheService() throws Exception {
        mvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"timeout-validation\",\"timeoutSeconds\":1.9}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"timeout-validation\",\"timeoutSeconds\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.timeoutSeconds").value(2));
    }
    @Test void rejectsTrailingJsonWithoutRegisteringTheService() throws Exception {
        String registration = "{\"name\":\"trailing-json-test\",\"timeoutSeconds\":30}";
        mvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON)
                .content(registration + " {}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON)
                .content(registration + " \n"))
                .andExpect(status().isCreated());
    }
    @Test void unknownServiceReturns404() throws Exception {
        mvc.perform(get("/api/v1/services/{id}", UUID.randomUUID())).andExpect(status().isNotFound());
    }
    @Test void deleteRemovesServiceAndRejectsFurtherRequestsForItsId() throws Exception {
        String location = mvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"retired-service\",\"timeoutSeconds\":30}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");

        mvc.perform(delete(location)).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get(location)).andExpect(status().isNotFound());
        mvc.perform(post(location + "/heartbeats")).andExpect(status().isNotFound());
        mvc.perform(delete(location)).andExpect(status().isNotFound());
    }
    @Test void healthIsAvailable() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }
}
