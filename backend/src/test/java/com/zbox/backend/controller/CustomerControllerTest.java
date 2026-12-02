package com.zbox.backend.controller;

import com.zbox.backend.dto.CustomerRequest;
import com.zbox.backend.dto.CustomerSummaryResponse;
import com.zbox.backend.dto.PageResponse;
import com.zbox.backend.enums.ErrorCode;
import com.zbox.backend.enums.Role;
import com.zbox.backend.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerControllerTest extends AbstractControllerTest {

    private static final String URL = "/api/customers";

    private static final String BODY_VALIDO = """
            {"name": "Joao Silva", "type": "PERSON"}
            """;

    // ---------------------------------------------------------------
    // POST /api/customers
    // ---------------------------------------------------------------

    @Test
    void criar_valido_devolve201ComLocation() throws Exception {
        when(customerService.create(any(CustomerRequest.class), eq("admin"))).thenReturn(clienteResponse(7L));

        mockMvc.perform(post(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/customers/7"))
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void criar_semNome_devolve400ComCampoObrigatorio() throws Exception {
        mockMvc.perform(post(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("REQUIRED"));
    }

    @Test
    void criar_nomeCurto_devolve400ComCodigoSize() throws Exception {
        mockMvc.perform(post(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Jo"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("SIZE"));
    }

    @Test
    void criar_telefoneInvalido_devolve400ComCodigoInvalid() throws Exception {
        mockMvc.perform(post(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Joao Silva", "phone": "123"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("phone"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("INVALID"));
    }

    @Test
    void criar_violacaoDeIntegridade_devolve409() throws Exception {
        when(customerService.create(any(CustomerRequest.class), any()))
                .thenThrow(new DataIntegrityViolationException("duplicado"));

        mockMvc.perform(post(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DATA_INTEGRITY_VIOLATION"));
    }

    @Test
    void criar_erroInesperado_devolve500SemVazarDetalhes() throws Exception {
        when(customerService.create(any(CustomerRequest.class), any()))
                .thenThrow(new RuntimeException("senha do banco: 123"));

        mockMvc.perform(post(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY_VALIDO))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Erro interno. Tente novamente mais tarde."));
    }

    // ---------------------------------------------------------------
    // GET /api/customers/{id}
    // ---------------------------------------------------------------

    @Test
    void buscarPorId_inexistente_devolve404() throws Exception {
        when(customerService.findById(99L))
                .thenThrow(new BusinessException(ErrorCode.CUSTOMER_NOT_FOUND, "Cliente não encontrado."));

        mockMvc.perform(get(URL + "/99").header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CUSTOMER_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Cliente não encontrado."))
                .andExpect(jsonPath("$.path").value("/api/customers/99"));
    }

    @Test
    void buscarPorId_idNaoNumerico_devolve400() throws Exception {
        mockMvc.perform(get(URL + "/abc").header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    // ---------------------------------------------------------------
    // GET /api/customers (listagem)
    // ---------------------------------------------------------------

    @Test
    void listar_semParametros_usaPadroes() throws Exception {
        when(customerService.findAll(null, "ACTIVE", null, 0, 20))
                .thenReturn(new PageResponse<CustomerSummaryResponse>(List.of(), 0, 20, 0L, 0));

        mockMvc.perform(get(URL).header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.size").value(20));

        verify(customerService).findAll(null, "ACTIVE", null, 0, 20);
    }

    @Test
    void listar_tipoInvalido_devolve400() throws Exception {
        mockMvc.perform(get(URL).param("type", "XPTO").header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    // ---------------------------------------------------------------
    // GET /api/customers/duplicates
    // ---------------------------------------------------------------

    @Test
    void duplicados_semParametros_devolveListaVazia() throws Exception {
        when(customerService.findDuplicates(null, null, null)).thenReturn(List.of());

        mockMvc.perform(get(URL + "/duplicates").header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ---------------------------------------------------------------
    // PATCH /api/customers/{id}/deactivate e /activate (@PreAuthorize)
    // ---------------------------------------------------------------

    @Test
    void desativar_admin_devolve200() throws Exception {
        when(customerService.deactivate(eq(1L), eq("admin"))).thenReturn(clienteResponse(1L));

        mockMvc.perform(patch(URL + "/1/deactivate").header("Authorization", tokenDe(Role.ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void desativar_manager_devolve200() throws Exception {
        when(customerService.deactivate(eq(1L), eq("manager"))).thenReturn(clienteResponse(1L));

        mockMvc.perform(patch(URL + "/1/deactivate").header("Authorization", tokenDe(Role.MANAGER)))
                .andExpect(status().isOk());
    }

    @Test
    void desativar_employee_devolve403ENaoChamaOService() throws Exception {
        mockMvc.perform(patch(URL + "/1/deactivate").header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        verify(customerService, never()).deactivate(any(), any());
    }

    @Test
    void ativar_employee_devolve403ENaoChamaOService() throws Exception {
        mockMvc.perform(patch(URL + "/1/activate").header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        verify(customerService, never()).activate(any(), any());
    }

    @Test
    void ativar_clienteJaAtivo_devolve409() throws Exception {
        when(customerService.activate(eq(1L), any()))
                .thenThrow(new BusinessException(ErrorCode.CUSTOMER_ALREADY_ACTIVE, "Cliente já está ativo."));

        mockMvc.perform(patch(URL + "/1/activate").header("Authorization", tokenDe(Role.ADMIN)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CUSTOMER_ALREADY_ACTIVE"));
    }
}
