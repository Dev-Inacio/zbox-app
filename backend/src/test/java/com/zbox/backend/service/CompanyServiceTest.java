package com.zbox.backend.service;

import com.zbox.backend.dto.CompanyAddressRequest;
import com.zbox.backend.dto.CompanyRequest;
import com.zbox.backend.dto.CompanyResponse;
import com.zbox.backend.enums.AuditEntity;
import com.zbox.backend.mapper.CompanyMapper;
import com.zbox.backend.model.Address;
import com.zbox.backend.model.AuditLog;
import com.zbox.backend.model.Company;
import com.zbox.backend.model.Usuario;
import com.zbox.backend.repository.AuditLogRepository;
import com.zbox.backend.repository.CompanyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {

    private static final Long COMPANY_ID = 1L;
    private static final String LOGIN = "admin";

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMapper companyMapper;

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private UsuarioService usuarioService;

    @InjectMocks
    private CompanyService companyService;

    // ---------------------------------------------------------------
    // MASSA DE TESTE
    // ---------------------------------------------------------------

    private Company montarEmpresa() {
        Address address = new Address();
        address.setCity("Manaus");
        address.setState("AM");

        Company company = new Company();
        company.setId(COMPANY_ID);
        company.setName("Zbox Esquadrias");
        company.setWhatsapp("92999990000");
        company.setAddress(address);
        return company;
    }

    // Request igual aos dados de montarEmpresa(): nenhuma mudanca
    private CompanyRequest montarRequestIgualAEmpresa() {
        CompanyAddressRequest address = new CompanyAddressRequest();
        address.setCity("Manaus");
        address.setState("AM");

        CompanyRequest request = new CompanyRequest();
        request.setName("Zbox Esquadrias");
        request.setWhatsapp("92999990000");
        request.setAddress(address);
        return request;
    }

    private Usuario montarUsuario() {
        Usuario usuario = new Usuario();
        usuario.setUsuario(LOGIN);
        usuario.setName("Admin");
        return usuario;
    }

    private void prepararSalvarComLog() {
        when(companyRepository.save(any(Company.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(usuarioService.buscarPorUsuario(LOGIN)).thenReturn(montarUsuario());
    }

    private AuditLog capturarLog() {
        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        return captor.getValue();
    }

    // ---------------------------------------------------------------
    // get
    // ---------------------------------------------------------------

    @Test
    void get_semEmpresaCadastrada_devolveRespostaPadrao() {
        CompanyResponse padrao = mock(CompanyResponse.class);
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.empty());
        when(companyMapper.defaultResponse()).thenReturn(padrao);

        assertSame(padrao, companyService.get());
    }

    @Test
    void get_comEmpresaCadastrada_devolveRespostaDoMapper() {
        Company company = montarEmpresa();
        CompanyResponse esperada = mock(CompanyResponse.class);
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
        when(companyMapper.toResponse(company)).thenReturn(esperada);

        assertSame(esperada, companyService.get());
    }

    // ---------------------------------------------------------------
    // update
    // ---------------------------------------------------------------

    @Test
    void update_primeiraVez_criaEmpresaEGravaLogCreated() {
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.empty());
        prepararSalvarComLog();

        companyService.update(montarRequestIgualAEmpresa(), LOGIN);

        ArgumentCaptor<Company> captor = ArgumentCaptor.forClass(Company.class);
        verify(companyRepository).save(captor.capture());
        assertEquals(COMPANY_ID, captor.getValue().getId());
        assertEquals("Admin", captor.getValue().getUpdatedBy());
        assertNotNull(captor.getValue().getUpdatedAt());

        AuditLog log = capturarLog();
        assertEquals("CREATED", log.getAction());
        assertEquals(AuditEntity.COMPANY, log.getEntityType());
        assertEquals(COMPANY_ID, log.getEntityId());
        assertEquals("Admin", log.getUserName());
    }

    @Test
    void update_mudandoNome_gravaLogUpdatedComDetalhe() {
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(montarEmpresa()));
        prepararSalvarComLog();
        CompanyRequest request = montarRequestIgualAEmpresa();
        request.setName("Zbox Nova");

        companyService.update(request, LOGIN);

        AuditLog log = capturarLog();
        assertEquals("UPDATED", log.getAction());
        assertEquals("name: Zbox Esquadrias → Zbox Nova", log.getDetail());
    }

    @Test
    void update_semMudanca_naoSalvaNemGravaLog() {
        Company company = montarEmpresa();
        CompanyResponse esperada = mock(CompanyResponse.class);
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
        when(companyMapper.toResponse(company)).thenReturn(esperada);

        CompanyResponse resposta = companyService.update(montarRequestIgualAEmpresa(), LOGIN);

        assertSame(esperada, resposta);
        verify(companyRepository, never()).save(any(Company.class));
        verify(auditLogRepository, never()).save(any(AuditLog.class));
    }

    @Test
    void update_detalheMuitoGrande_cortaEm2000Caracteres() {
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(montarEmpresa()));
        prepararSalvarComLog();
        CompanyRequest request = montarRequestIgualAEmpresa();
        request.setName("x".repeat(3000));

        companyService.update(request, LOGIN);

        assertEquals(2000, capturarLog().getDetail().length());
    }
}
