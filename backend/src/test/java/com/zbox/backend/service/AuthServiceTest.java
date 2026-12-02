package com.zbox.backend.service;

import com.zbox.backend.dto.LoginRequest;
import com.zbox.backend.dto.LoginResponse;
import com.zbox.backend.enums.Role;
import com.zbox.backend.model.Usuario;
import com.zbox.backend.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String LOGIN = "admin";
    private static final String SENHA = "123456";

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @Mock
    private UsuarioService usuarioService;

    @InjectMocks
    private AuthService authService;

    // ---------------------------------------------------------------
    // MASSA DE TESTE
    // ---------------------------------------------------------------

    private LoginRequest montarLoginRequest() {
        LoginRequest request = new LoginRequest();
        request.setEmail(LOGIN);
        request.setPassword(SENHA);
        return request;
    }

    private Usuario montarUsuario() {
        Usuario usuario = new Usuario();
        usuario.setUsuario(LOGIN);
        usuario.setName("Administrador");
        usuario.setRole(Role.ADMIN);
        return usuario;
    }

    // ---------------------------------------------------------------
    // login
    // ---------------------------------------------------------------

    @Test
    void login_valido_devolveTokenEDadosDoUsuario() {
        when(usuarioService.buscarPorUsuario(LOGIN)).thenReturn(montarUsuario());
        when(jwtService.gerarToken(LOGIN)).thenReturn("token-abc");
        when(jwtService.getExpiracaoSegundos()).thenReturn(3600L);

        LoginResponse resposta = authService.login(montarLoginRequest());

        assertEquals("token-abc", resposta.getAccessToken());
        assertEquals("Bearer", resposta.getTokenType());
        assertEquals(3600L, resposta.getExpiresIn());
        assertEquals(LOGIN, resposta.getUser().getEmail());
        assertEquals("Administrador", resposta.getUser().getName());
        assertEquals("ADMIN", resposta.getUser().getRole());
    }

    @Test
    void login_valido_autenticaComUsuarioESenhaInformados() {
        when(usuarioService.buscarPorUsuario(LOGIN)).thenReturn(montarUsuario());
        when(jwtService.gerarToken(LOGIN)).thenReturn("token-abc");

        authService.login(montarLoginRequest());

        ArgumentCaptor<Authentication> captor = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(captor.capture());
        assertEquals(LOGIN, captor.getValue().getPrincipal());
        assertEquals(SENHA, captor.getValue().getCredentials());
    }

    @Test
    void login_senhaErrada_propagaErroENaoGeraToken() {
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(BadCredentialsException.class, () -> authService.login(montarLoginRequest()));

        verify(usuarioService, never()).buscarPorUsuario(any());
        verify(jwtService, never()).gerarToken(any());
    }
}
