package com.inkomoko.mobilebanking.controllers;

import com.inkomoko.mobilebanking.config.InkomokoProperties;
import com.inkomoko.mobilebanking.services.CountryService;
import com.inkomoko.mobilebanking.services.UssdFlowService;
import com.inkomoko.mobilebanking.services.UssdFlowService.Inbound;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Comviva gateways send the same four fields either as JSON or as query parameters,
 * and either as GET or POST.
 */
@ExtendWith(MockitoExtension.class)
class UssdControllerComvivaBindingTest {

    private static final String JSON = """
            {"sessionId":"174438462003499444546","input":"*311#","newRequest":"1","msisdn":"250788000001"}
            """;

    @Mock private UssdFlowService flow;
    @Mock private CountryService countries;
    @Mock private InkomokoProperties props;

    private MockMvc mvc;

    @BeforeEach
    void setup() {
        when(props.getUssd()).thenReturn(new InkomokoProperties.Ussd());
        when(countries.serviceCode()).thenReturn("311");
        when(flow.handle(any())).thenReturn(new UssdFlowService.Result("Welcome", true, null));
        mvc = MockMvcBuilders.standaloneSetup(new UssdController(flow, countries, props)).build();
    }

    @Test
    void postJsonBody() throws Exception {
        mvc.perform(post("/api/ussd").contentType(MediaType.APPLICATION_JSON).content(JSON))
                .andExpect(status().isOk())
                .andExpect(header().string("Freeflow", "FC"));
        assertInbound();
    }

    @Test
    void getJsonBody() throws Exception {
        mvc.perform(get("/api/ussd").contentType(MediaType.APPLICATION_JSON).content(JSON))
                .andExpect(status().isOk());
        assertInbound();
    }

    @Test
    void postQueryParameters() throws Exception {
        mvc.perform(post("/api/ussd")
                        .param("sessionId", "174438462003499444546")
                        .param("input", "*311#")
                        .param("newRequest", "1")
                        .param("msisdn", "250788000001"))
                .andExpect(status().isOk());
        assertInbound();
    }

    @Test
    void getQueryParametersAcceptsLowerCaseNames() throws Exception {
        mvc.perform(get("/api/ussd")
                        .param("sessionid", "174438462003499444546")
                        .param("input", "*311#")
                        .param("newrequest", "1")
                        .param("msisdn", "250788000001"))
                .andExpect(status().isOk());
        assertInbound();
    }

    @Test
    void postJsonAcceptsNewRequestAsANumber() throws Exception {
        String body = """
                {"sessionId":"174438462003499444546","input":"*311#","newRequest":1,"msisdn":"250788000001"}
                """;
        mvc.perform(post("/api/ussd").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        assertInbound();
    }

    @Test
    void jsonFieldWinsWhenTheSameCallAlsoSendsQueryParameters() throws Exception {
        mvc.perform(post("/api/ussd")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON)
                        .param("sessionId", "query-session")
                        .param("msisdn", "250788000099"))
                .andExpect(status().isOk());
        assertInbound();
    }

    private void assertInbound() {
        ArgumentCaptor<Inbound> captor = ArgumentCaptor.forClass(Inbound.class);
        verify(flow).handle(captor.capture());
        Inbound inbound = captor.getValue();
        assertEquals("174438462003499444546", inbound.sessionId());
        assertEquals("250788000001", inbound.msisdn());
        assertEquals("*311#", inbound.rawInput());
        assertEquals(1, inbound.newRequest());
    }
}
