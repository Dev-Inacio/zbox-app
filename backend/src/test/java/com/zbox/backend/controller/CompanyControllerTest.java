package com.zbox.backend.controller;

import com.zbox.backend.dto.CompanyAddressResponse;
import com.zbox.backend.dto.CompanyRequest;
import com.zbox.backend.dto.CompanyResponse;
import com.zbox.backend.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CompanyControllerTest extends AbstractControllerTest {

    private static final String URL = "/api/company";

    private static final String BODY_VALIDO = """
            {"name": "Zbox Esquadrias", "whatsapp": "92999990000", "address": {"city": "Manaus", "state": "AM"}}
            """;

    private CompanyResponse empresaResponse() {
        return new CompanyResponse("Zbox Esquadrias", "Esquadrias sob medida", "92999990000", null, "Admin", null,
                new CompanyAddressResponse(null, null, null, null, null, "Manaus", "AM"));
    }

    // ---------------------------------------------------------------
    // GET /api/company
    // ---------------------------------------------------------------

    @Test
    void buscar_comToken_devolve200() throws Exception {
        when(companyService.get()).thenReturn(empresaResponse());

        mockMvc.perform(get(URL).header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Zbox Esquadrias"));
    }

    @Test
    void buscar_semToken_devolve401() throws Exception {
        mockMvc.perform(get(URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    // ---------------------------------------------------------------
    // PUT /api/company (@PreAuthorize ADMIN ou MANAGER)
    // ---------------------------------------------------------------

    @Test
    void atualizar_admin_devolve200() throws Exception {
        when(companyService.update(any(CompanyRequest.class), eq("admin"))).thenReturn(empresaResponse());

        mockMvc.perform(put(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY_VALIDO))
                .andExpect(status().isOk());
    }

    @Test
    void atualizar_manager_devolve200() throws Exception {
        when(companyService.update(any(CompanyRequest.class), eq("manager"))).thenReturn(empresaResponse());

        mockMvc.perform(put(URL)
                        .header("Authorization", tokenDe(Role.MANAGER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY_VALIDO))
                .andExpect(status().isOk());
    }

    @Test
    void atualizar_employee_devolve403ENaoChamaOService() throws Exception {
        mockMvc.perform(put(URL)
                        .header("Authorization", tokenDe(Role.EMPLOYEE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY_VALIDO))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        verify(companyService, never()).update(any(), any());
    }

    @Test
    void atualizar_semEndereco_devolve400() throws Exception {
        mockMvc.perform(put(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Zbox Esquadrias", "whatsapp": "92999990000"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("address"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("REQUIRED"));
    }

    @Test
    void atualizar_whatsappInvalido_devolve400() throws Exception {
        mockMvc.perform(put(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Zbox Esquadrias", "whatsapp": "abc", "address": {"city": "Manaus", "state": "AM"}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("whatsapp"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("INVALID"));
    }

    @Test
    void atualizar_estadoInvalido_devolve400ApontandoOCampoDoEndereco() throws Exception {
        mockMvc.perform(put(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Zbox Esquadrias", "whatsapp": "92999990000", "address": {"city": "Manaus", "state": "XX"}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("address.state"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("INVALID"));
    }
}
