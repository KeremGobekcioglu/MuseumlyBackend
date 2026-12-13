package com.kg.museumly.backend.controller;

import com.kg.museumly.backend.dtos.artwork.ArtworkItem;
import com.kg.museumly.backend.dtos.artwork.ArtworkListPage;
import com.kg.museumly.backend.dtos.artwork.ListEntry;
import com.kg.museumly.backend.service.ArtworkListService;
import com.kg.museumly.backend.service.ArtworkListService.Direction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ArtworkListController.class)
@AutoConfigureMockMvc(addFilters = false)
class ArtworkListControllerTest {

    private static final String LIST = "/artwork-lists/asia";
    private static final String ERA_LIST = "/artwork-lists/asia/eras/1600s";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ArtworkListService service;

    private static Optional<ArtworkListPage> emptyPage() {
        return Optional.of(new ArtworkListPage(List.of(), false));
    }

    private void listReturns(Optional<ArtworkListPage> page) {
        when(service.listPage(any(), any(), anyInt(), anyInt())).thenReturn(page);
    }

    @Test
    void okPage_sendsTheContractJson() throws Exception {
        // Every field gets a different value, so a swapped pair also fails.
        ArtworkItem item = new ArtworkItem(
                "cleveland", "149146", "Raft Cup", "Zhu Bishan", "Chinese, active 1300s",
                "1345", 1345, "Silver", "Chinese Art", "silver", "16 x 20 cm",
                "Purchase", "China", "Yuan dynasty",
                "https://img/web.jpg", "https://img/print.jpg", 800, 600,
                "A cup shaped like a raft.", "The poem is engraved.");
        listReturns(Optional.of(new ArtworkListPage(List.of(new ListEntry(7, item)), true)));

        // STRICT: a renamed, missing or extra key fails.
        mockMvc.perform(get(LIST))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "items": [
                            {
                              "position": 7,
                              "artwork": {
                                "source": "cleveland",
                                "sourceId": "149146",
                                "title": "Raft Cup",
                                "artist": "Zhu Bishan",
                                "artistBio": "Chinese, active 1300s",
                                "objectDate": "1345",
                                "beginYear": 1345,
                                "classification": "Silver",
                                "department": "Chinese Art",
                                "medium": "silver",
                                "dimensions": "16 x 20 cm",
                                "creditLine": "Purchase",
                                "culture": "China",
                                "period": "Yuan dynasty",
                                "imageSmallUrl": "https://img/web.jpg",
                                "imageUrl": "https://img/print.jpg",
                                "imageWidth": 800,
                                "imageHeight": 600,
                                "description": "A cup shaped like a raft.",
                                "didYouKnow": "The poem is engraved."
                              }
                            }
                          ],
                          "hasMore": true
                        }
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void missingValues_areSentAsNull() throws Exception {
        // Only the four never-null fields are set; the rest must arrive as null, not be left out.
        ArtworkItem item = new ArtworkItem(
                "met", "1", "Untitled", null, null, null, null, null, null, null, null,
                null, null, null, "https://img/small.jpg", null, null, null, null, null);
        listReturns(Optional.of(new ArtworkListPage(List.of(new ListEntry(1, item)), false)));

        mockMvc.perform(get(LIST))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "items": [
                            {
                              "position": 1,
                              "artwork": {
                                "source": "met", "sourceId": "1", "title": "Untitled",
                                "artist": null, "artistBio": null, "objectDate": null,
                                "beginYear": null, "classification": null, "department": null,
                                "medium": null, "dimensions": null, "creditLine": null,
                                "culture": null, "period": null,
                                "imageSmallUrl": "https://img/small.jpg", "imageUrl": null,
                                "imageWidth": null, "imageHeight": null,
                                "description": null, "didYouKnow": null
                              }
                            }
                          ],
                          "hasMore": false
                        }
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void noParameters_startOfListWithDefaultSize() throws Exception {
        listReturns(emptyPage());
        mockMvc.perform(get(LIST)).andExpect(status().isOk());
        verify(service).listPage("asia", Direction.AFTER, 0, 20);
    }

    @Test
    void after_reachesTheServiceAsAfter() throws Exception {
        listReturns(emptyPage());
        mockMvc.perform(get(LIST).param("after", "339").param("size", "5")).andExpect(status().isOk());
        verify(service).listPage("asia", Direction.AFTER, 339, 5);
    }

    @Test
    void before_reachesTheServiceAsBefore() throws Exception {
        listReturns(emptyPage());
        mockMvc.perform(get(LIST).param("before", "340")).andExpect(status().isOk());
        verify(service).listPage("asia", Direction.BEFORE, 340, 20);
    }

    @Test
    void eraPath_reachesTheEraMethod() throws Exception {
        when(service.eraListPage(any(), any(), any(), anyInt(), anyInt())).thenReturn(emptyPage());
        mockMvc.perform(get(ERA_LIST).param("after", "10")).andExpect(status().isOk());
        verify(service).eraListPage("asia", "1600s", Direction.AFTER, 10, 20);
    }

    @Test
    void edgeValues_areAccepted() throws Exception {
        listReturns(emptyPage());
        mockMvc.perform(get(LIST + "?size=1")).andExpect(status().isOk());
        mockMvc.perform(get(LIST + "?size=50")).andExpect(status().isOk());
        mockMvc.perform(get(LIST + "?after=0")).andExpect(status().isOk());
        mockMvc.perform(get(LIST + "?before=0")).andExpect(status().isOk());
    }

    // ---- 404: the service says the list was never built ----

    @Test
    void unknownList_is404() throws Exception {
        listReturns(Optional.empty());
        mockMvc.perform(get("/artwork-lists/modern"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("LIST_NOT_FOUND"));
    }

    @Test
    void unknownEraList_is404() throws Exception {
        when(service.eraListPage(any(), any(), any(), anyInt(), anyInt())).thenReturn(Optional.empty());
        mockMvc.perform(get("/artwork-lists/featured/eras/1600s"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("LIST_NOT_FOUND"));
    }

    // ---- 400 from our checks: status, our code, and the service never called ----

    private void expectBadRequest(String query, String code) throws Exception {
        mockMvc.perform(get(LIST + "?" + query))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(code));
        verifyNoInteractions(service);
    }

    @Test
    void afterAndBefore_is400() throws Exception {
        expectBadRequest("after=1&before=5", "INVALID_PAGING");
    }

    @Test
    void bothWithANegative_isStillPaging() throws Exception {
        expectBadRequest("after=-1&before=5", "INVALID_PAGING");
    }

    @Test
    void negativeAfter_is400() throws Exception {
        expectBadRequest("after=-1", "INVALID_POSITION");
    }

    @Test
    void negativeBefore_is400() throws Exception {
        expectBadRequest("before=-1", "INVALID_POSITION");
    }

    @Test
    void sizeBelowRange_is400() throws Exception {
        expectBadRequest("size=0", "INVALID_SIZE");
    }

    @Test
    void sizeAboveRange_is400() throws Exception {
        expectBadRequest("size=51", "INVALID_SIZE");
    }

    // ---- 400 from Spring itself (no code): must stay 400, never the catch-all 500 ----

    @Test
    void nonNumber_is400() throws Exception {
        mockMvc.perform(get(LIST + "?after=abc")).andExpect(status().isBadRequest());
        mockMvc.perform(get(LIST + "?size=big")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}