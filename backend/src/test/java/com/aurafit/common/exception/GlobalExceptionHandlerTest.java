package com.aurafit.common.exception;

import io.jsonwebtoken.MalformedJwtException;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ProbeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void mapsJwtExceptionTo401() throws Exception {
        mockMvc.perform(get("/probe/jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void mapsMalformedJsonTo400() throws Exception {
        mockMvc.perform(post("/probe/body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void mapsMissingRequiredQueryParamTo400() throws Exception {
        mockMvc.perform(get("/probe/required-param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void mapsPathVariableTypeMismatchTo400() throws Exception {
        mockMvc.perform(get("/probe/items/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void mapsConstraintViolationTo400() throws Exception {
        mockMvc.perform(get("/probe/constraint"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void mapsUnhandledExceptionTo500WithoutLeakingInternalMessage() throws Exception {
        mockMvc.perform(get("/probe/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message", not(containsString("secret-db-password"))));
    }

    @RestController
    @RequestMapping("/probe")
    static class ProbeController {

        record Payload(String name) {}

        @GetMapping("/jwt")
        void jwt() {
            throw new MalformedJwtException("invalid signature");
        }

        @PostMapping("/body")
        String body(@RequestBody Payload payload) {
            return payload.name();
        }

        @GetMapping("/required-param")
        String requiredParam(@RequestParam String code) {
            return code;
        }

        @GetMapping("/items/{id}")
        Long item(@PathVariable Long id) {
            return id;
        }

        @GetMapping("/constraint")
        void constraint() {
            throw new ConstraintViolationException("invalid", Set.of());
        }

        @GetMapping("/boom")
        void boom() {
            throw new RuntimeException("secret-db-password leaked");
        }
    }
}
