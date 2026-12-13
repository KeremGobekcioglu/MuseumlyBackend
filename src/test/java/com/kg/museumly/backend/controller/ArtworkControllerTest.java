package com.kg.museumly.backend.controller;

import com.kg.museumly.backend.dtos.artwork.ArtworkItem;
import com.kg.museumly.backend.service.ArtworkService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ArtworkController.class)
@AutoConfigureMockMvc(addFilters = false)
public class ArtworkControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ArtworkService service;

    @Test
    void found_returnsTheArtworkItselfWithoutAWrapper() throws Exception {
        ArtworkItem item = new ArtworkItem(
                "met", "436535", "Wheat Field", null, null, null, null, null, null, null, null,
                null, null, null, "https://img/small.jpg", null, null, null, null, null);
        when(service.find(any(), any())).thenReturn(Optional.of(item));

        mockMvc.perform(get("/artworks/met/436535"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("met"))
                .andExpect(jsonPath("$.sourceId").value("436535"))
                .andExpect(jsonPath("$.position").doesNotExist())
                .andExpect(jsonPath("$.artwork").doesNotExist());
        verify(service).find("met", "436535");
    }

    @Test
    void notFound_is404WithCode() throws Exception {
        when(service.find(any(), any())).thenReturn(Optional.empty());

        mockMvc.perform(get("/artworks/louvre/1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ARTWORK_NOT_FOUND"));
    }
}
