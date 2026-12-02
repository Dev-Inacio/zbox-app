package com.zbox.backend.controller;

import com.zbox.backend.enums.Role;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testa o filtro JWT e a regra "toda rota exige token, menos o login".
 * Usa GET /api/customers/1 como rota protegida de exemplo.
 */
class SecurityTest extends AbstractControllerTest {

    private static final String ROTA_PROTEGIDA = "/api/customers/1";

    @Test
    void semToken_devolve401() throws Exception {
        mockMvc.perform(get(ROTA_PROTEGIDA))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value(ROTA_PROTEGIDA));
    }

    @Test
    void headerSemPrefixoBearer_devolve401() throws Exception {
        mockMvc.perform(get(ROTA_PROTEGIDA).header("Authorization", "qualquer-coisa"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void tokenLixo_devolve401() throws Exception {
        mockMvc.perform(get(ROTA_PROTEGIDA).header("Authorization", "Bearer isso-nao-e-um-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void tokenAssinadoComOutraChave_devolve401() throws Exception {
        String token = Jwts.builder()
                .subject("admin")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor("outra-chave-".repeat(8).getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get(ROTA_PROTEGIDA).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenExpirado_devolve401() throws Exception {
        String token = Jwts.builder()
                .subject("admin")
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get(ROTA_PROTEGIDA).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenValidoDeUsuarioQueNaoExisteMais_devolve401() throws Exception {
        String token = jwtService.gerarToken("fantasma");
        when(usuarioService.buscarPorUsuario("fantasma")).thenThrow(new UsernameNotFoundException("Usuário Não Existe"));

        mockMvc.perform(get(ROTA_PROTEGIDA).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenValido_devolve200() throws Exception {
        when(customerService.findById(1L)).thenReturn(clienteResponse(1L));

        mockMvc.perform(get(ROTA_PROTEGIDA).header("Authorization", tokenDe(Role.EMPLOYEE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void rotaInexistenteComToken_devolve404() throws Exception {
        mockMvc.perform(get("/api/rota-que-nao-existe").header("Authorization", tokenDe(Role.ADMIN)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
