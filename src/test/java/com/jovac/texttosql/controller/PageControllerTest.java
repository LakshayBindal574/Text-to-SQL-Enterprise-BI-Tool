package com.jovac.texttosql.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class PageControllerTest {
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PageController()).build();

    @Test
    void schemaPageServesTheFrontend() throws Exception {
        mockMvc.perform(get("/schema"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void healthPageServesTheFrontend() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }
}
