package com.zbox.backend.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String SEGREDO_A = "A".repeat(64);
    private static final String SEGREDO_B = "B".repeat(64);

    // ---------------------------------------------------------------
    // MASSA DE TESTE
    // ---------------------------------------------------------------

    // JwtService le segredo e expiracao por @Value, entao aqui preenchemos na mao
    private JwtService criarJwtService(String segredo, long expiracaoSegundos) {
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "jwtSecret", segredo);
        ReflectionTestUtils.setField(jwtService, "expiracaoSegundos", expiracaoSegundos);
        jwtService.init();
        return jwtService;
    }

    // ---------------------------------------------------------------
    // gerarToken / extrairUsuario
    // ---------------------------------------------------------------

    @Test
    void gerarToken_extrairUsuario_devolveOMesmoUsuario() {
        JwtService jwtService = criarJwtService(SEGREDO_A, 3600);

        String token = jwtService.gerarToken("admin");

        assertEquals("admin", jwtService.extrairUsuario(token));
    }

    @Test
    void gerarToken_usuariosDiferentes_geramTokensDiferentes() {
        JwtService jwtService = criarJwtService(SEGREDO_A, 3600);

        String tokenAdmin = jwtService.gerarToken("admin");
        String tokenManager = jwtService.gerarToken("manager");

        assertNotEquals(tokenAdmin, tokenManager);
        assertEquals("manager", jwtService.extrairUsuario(tokenManager));
    }

    @Test
    void extrairUsuario_tokenExpirado_lancaExpiredJwtException() {
        JwtService jwtService = criarJwtService(SEGREDO_A, -60);

        String token = jwtService.gerarToken("admin");

        assertThrows(ExpiredJwtException.class, () -> jwtService.extrairUsuario(token));
    }

    @Test
    void extrairUsuario_tokenAssinadoComOutraChave_lancaJwtException() {
        JwtService emissor = criarJwtService(SEGREDO_B, 3600);
        JwtService validador = criarJwtService(SEGREDO_A, 3600);

        String token = emissor.gerarToken("admin");

        assertThrows(JwtException.class, () -> validador.extrairUsuario(token));
    }

    @Test
    void extrairUsuario_assinaturaAdulterada_lancaJwtException() {
        JwtService jwtService = criarJwtService(SEGREDO_A, 3600);
        String[] partes = jwtService.gerarToken("admin").split("\\.");
        String assinatura = partes[2];
        char primeiroCharTrocado = assinatura.charAt(0) == 'A' ? 'B' : 'A';
        String adulterado = partes[0] + "." + partes[1] + "." + primeiroCharTrocado + assinatura.substring(1);

        assertThrows(JwtException.class, () -> jwtService.extrairUsuario(adulterado));
    }

    @Test
    void extrairUsuario_textoQualquer_lancaJwtException() {
        JwtService jwtService = criarJwtService(SEGREDO_A, 3600);

        assertThrows(JwtException.class, () -> jwtService.extrairUsuario("isso-nao-e-um-token"));
    }

    // ---------------------------------------------------------------
    // getExpiracaoSegundos
    // ---------------------------------------------------------------

    @Test
    void getExpiracaoSegundos_devolveOValorConfigurado() {
        JwtService jwtService = criarJwtService(SEGREDO_A, 28800);

        assertEquals(28800L, jwtService.getExpiracaoSegundos());
    }
}
