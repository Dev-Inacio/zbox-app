package com.zbox.backend.controller;

import com.zbox.backend.dto.AddressRequest;
import com.zbox.backend.dto.CustomerResponse;
import com.zbox.backend.dto.QuoteResponse;
import com.zbox.backend.enums.CustomerStatus;
import com.zbox.backend.enums.CustomerType;
import com.zbox.backend.enums.QuoteStatus;
import com.zbox.backend.enums.Role;
import com.zbox.backend.model.Usuario;
import com.zbox.backend.security.JwtService;
import com.zbox.backend.service.AuthService;
import com.zbox.backend.service.CompanyService;
import com.zbox.backend.service.CustomerService;
import com.zbox.backend.service.QuoteService;
import com.zbox.backend.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;

/**
 * Base de todos os testes de controller.
 * Sobe a aplicacao inteira (seguranca, filtro JWT, handler de erros reais),
 * mas troca os services por mocks: aqui testamos HTTP, nao regra de negocio.
 */
@SpringBootTest
@AutoConfigureMockMvc
abstract class AbstractControllerTest {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JwtService jwtService;

    @Value("${jwt.secret}")
    protected String jwtSecret;

    @MockitoBean
    protected AuthService authService;

    @MockitoBean
    protected CustomerService customerService;

    @MockitoBean
    protected QuoteService quoteService;

    @MockitoBean
    protected CompanyService companyService;

    @MockitoBean
    protected UsuarioService usuarioService;

    // ---------------------------------------------------------------
    // MASSA DE TESTE COMPARTILHADA
    // ---------------------------------------------------------------

    // Devolve o valor do header Authorization para um usuario com o perfil pedido.
    // O login do usuario e o nome do perfil em minusculo ("admin", "manager", "employee").
    protected String tokenDe(Role role) {
        String login = role.name().toLowerCase();

        Usuario usuario = new Usuario();
        usuario.setUsuario(login);
        usuario.setSenha("senha-qualquer");
        usuario.setName("Usuario " + login);
        usuario.setRole(role);
        when(usuarioService.buscarPorUsuario(login)).thenReturn(usuario);

        return "Bearer " + jwtService.gerarToken(login);
    }

    protected CustomerResponse clienteResponse(Long id) {
        return new CustomerResponse(id, "Joao Silva", CustomerType.PERSON, null, null,
                (AddressRequest) null, null, CustomerStatus.ACTIVE, Instant.now(), Instant.now(), null, null);
    }

    protected QuoteResponse orcamentoResponse(Long id) {
        return new QuoteResponse(id, "000001", 1, 1, QuoteStatus.DRAFT, null, List.of(),
                0L, null, 0L, 0L, 0L, null, null, null,
                Instant.now(), null, null, null, null,
                null, null, null, List.of(), null);
    }
}
