package com.zbox.backend.controller;

import com.zbox.backend.dto.PageResponse;
import com.zbox.backend.dto.QuoteCreateRequest;
import com.zbox.backend.dto.QuoteSummaryResponse;
import com.zbox.backend.enums.ErrorCode;
import com.zbox.backend.enums.Role;
import com.zbox.backend.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class QuoteControllerTest extends AbstractControllerTest {

    private static final String URL = "/api/quotes";

    private static final String BODY_UPDATE_VALIDO = """
            {"items": [{"description": "Janela de correr", "chargeType": "UNIT", "quantity": 2, "unit": "un", "unitPriceCents": 50000}]}
            """;

    // ---------------------------------------------------------------
    // POST /api/quotes
    // ---------------------------------------------------------------

    @Test
    void criar_valido_devolve201ComLocation() throws Exception {
        when(quoteService.create(any(QuoteCreateRequest.class), eq("admin"))).thenReturn(orcamentoResponse(5L));

        mockMvc.perform(post(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId": 10}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/quotes/5"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void criar_semCliente_devolve400ComCampoObrigatorio() throws Exception {
        mockMvc.perform(post(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("customerId"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("REQUIRED"));
    }

    @Test
    void criar_contentTypeErrado_devolve415() throws Exception {
        mockMvc.perform(post(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("10"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void criar_clienteInativo_devolve409() throws Exception {
        when(quoteService.create(any(QuoteCreateRequest.class), any()))
                .thenThrow(new BusinessException(ErrorCode.CUSTOMER_INACTIVE, "Cliente inativo não pode receber orçamento."));

        mockMvc.perform(post(URL)
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId": 10}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CUSTOMER_INACTIVE"));
    }

    // ---------------------------------------------------------------
    // GET /api/quotes, /api/quotes/{id}, /api/quotes/counts
    // ---------------------------------------------------------------

    @Test
    void buscarPorId_comVersao_repassaAVersaoParaOService() throws Exception {
        when(quoteService.findById(1L, 2)).thenReturn(orcamentoResponse(1L));

        mockMvc.perform(get(URL + "/1").param("version", "2").header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isOk());

        verify(quoteService).findById(1L, 2);
    }

    @Test
    void buscarPorId_inexistente_devolve404() throws Exception {
        when(quoteService.findById(99L, null))
                .thenThrow(new BusinessException(ErrorCode.QUOTE_NOT_FOUND, "Orçamento não encontrado."));

        mockMvc.perform(get(URL + "/99").header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("QUOTE_NOT_FOUND"));
    }

    @Test
    void listar_semParametros_usaPadroes() throws Exception {
        when(quoteService.findAll(null, null, null, null, 0, 20))
                .thenReturn(new PageResponse<QuoteSummaryResponse>(List.of(), 0, 20, 0L, 0));

        mockMvc.perform(get(URL).header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(20));

        verify(quoteService).findAll(null, null, null, null, 0, 20);
    }

    @Test
    void listar_periodoInvalido_devolve400() throws Exception {
        when(quoteService.findAll(any(), any(), eq("LAST_7"), any(), eq(0), eq(20)))
                .thenThrow(new BusinessException(ErrorCode.INVALID_PARAMETER, "Período inválido."));

        mockMvc.perform(get(URL).param("period", "LAST_7").header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.message").value("Período inválido."));
    }

    @Test
    void contagens_devolve200ComTotaisPorStatus() throws Exception {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("ALL", 5L);
        counts.put("DRAFT", 2L);
        when(quoteService.counts()).thenReturn(counts);

        mockMvc.perform(get(URL + "/counts").header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ALL").value(5))
                .andExpect(jsonPath("$.DRAFT").value(2));
    }

    // ---------------------------------------------------------------
    // PUT /api/quotes/{id}
    // ---------------------------------------------------------------

    @Test
    void atualizar_valido_devolve200() throws Exception {
        when(quoteService.update(eq(1L), any(), eq("admin"))).thenReturn(orcamentoResponse(1L));

        mockMvc.perform(put(URL + "/1")
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY_UPDATE_VALIDO))
                .andExpect(status().isOk());
    }

    @Test
    void atualizar_semListaDeItens_devolve400() throws Exception {
        mockMvc.perform(put(URL + "/1")
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("items"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("REQUIRED"));
    }

    @Test
    void atualizar_itemSemDescricao_devolve400ApontandoOCampoDoItem() throws Exception {
        mockMvc.perform(put(URL + "/1")
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items": [{"chargeType": "UNIT", "quantity": 1, "unitPriceCents": 1000}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("items[0].description"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("REQUIRED"));
    }

    @Test
    void atualizar_orcamentoNaoEditavel_devolve409() throws Exception {
        when(quoteService.update(eq(1L), any(), any()))
                .thenThrow(new BusinessException(ErrorCode.QUOTE_NOT_EDITABLE, "Só orçamentos em rascunho podem ser editados."));

        mockMvc.perform(put(URL + "/1")
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY_UPDATE_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("QUOTE_NOT_EDITABLE"));
    }

    // ---------------------------------------------------------------
    // POST /api/quotes/{id}/confirm, back-to-draft
    // ---------------------------------------------------------------

    @Test
    void confirmar_valido_devolve200() throws Exception {
        when(quoteService.confirm(1L, "admin")).thenReturn(orcamentoResponse(1L));

        mockMvc.perform(post(URL + "/1/confirm").header("Authorization", tokenDe(Role.ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void confirmar_semItens_devolve422() throws Exception {
        when(quoteService.confirm(eq(1L), any()))
                .thenThrow(new BusinessException(ErrorCode.QUOTE_CANNOT_BE_CONFIRMED, "O orçamento precisa ter ao menos um item."));

        mockMvc.perform(post(URL + "/1/confirm").header("Authorization", tokenDe(Role.ADMIN)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("QUOTE_CANNOT_BE_CONFIRMED"));
    }

    @Test
    void confirmar_transicaoInvalida_devolve409() throws Exception {
        when(quoteService.confirm(eq(1L), any()))
                .thenThrow(new BusinessException(ErrorCode.INVALID_QUOTE_STATUS_TRANSITION, "Operação não permitida para o status atual do orçamento."));

        mockMvc.perform(post(URL + "/1/confirm").header("Authorization", tokenDe(Role.ADMIN)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_QUOTE_STATUS_TRANSITION"));
    }

    @Test
    void voltarParaRascunho_valido_devolve200() throws Exception {
        when(quoteService.backToDraft(1L, "admin")).thenReturn(orcamentoResponse(1L));

        mockMvc.perform(post(URL + "/1/back-to-draft").header("Authorization", tokenDe(Role.ADMIN)))
                .andExpect(status().isOk());
    }

    // ---------------------------------------------------------------
    // POST /api/quotes/{id}/dispatches, approve, reject, cancel
    // ---------------------------------------------------------------

    @Test
    void despachar_valido_devolve200() throws Exception {
        when(quoteService.dispatch(eq(1L), any(), eq("admin"))).thenReturn(orcamentoResponse(1L));

        mockMvc.perform(post(URL + "/1/dispatches")
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"channel": "PDF"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void despachar_semCanal_devolve400() throws Exception {
        mockMvc.perform(post(URL + "/1/dispatches")
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("channel"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("REQUIRED"));
    }

    @Test
    void despachar_canalInvalido_devolve400Malformado() throws Exception {
        mockMvc.perform(post(URL + "/1/dispatches")
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"channel": "POMBO_CORREIO"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void aprovar_valido_devolve200() throws Exception {
        when(quoteService.approve(eq(1L), any(), eq("admin"))).thenReturn(orcamentoResponse(1L));

        mockMvc.perform(post(URL + "/1/approve")
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"method": "PHONE"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void cancelar_semCorpo_devolve400() throws Exception {
        mockMvc.perform(post(URL + "/1/cancel")
                        .header("Authorization", tokenDe(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    // ---------------------------------------------------------------
    // POST /api/quotes/{id}/versions
    // ---------------------------------------------------------------

    @Test
    void criarVersao_semCorpo_devolve201ComLocation() throws Exception {
        when(quoteService.createVersion(eq(1L), isNull(), eq("admin"))).thenReturn(orcamentoResponse(2L));

        mockMvc.perform(post(URL + "/1/versions").header("Authorization", tokenDe(Role.ADMIN)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/quotes/2"));
    }

    // ---------------------------------------------------------------
    // Erros gerais
    // ---------------------------------------------------------------

    @Test
    void metodoNaoPermitido_devolve405() throws Exception {
        mockMvc.perform(delete(URL + "/1").header("Authorization", tokenDe(Role.ADMIN)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }
}
