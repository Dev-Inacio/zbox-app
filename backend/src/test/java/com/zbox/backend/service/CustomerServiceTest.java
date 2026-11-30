package com.zbox.backend.service;

import com.zbox.backend.dto.CustomerHistoryResponse;
import com.zbox.backend.dto.CustomerRequest;
import com.zbox.backend.dto.CustomerResponse;
import com.zbox.backend.dto.CustomerSummaryResponse;
import com.zbox.backend.dto.PageResponse;
import com.zbox.backend.enums.CustomerAction;
import com.zbox.backend.enums.CustomerStatus;
import com.zbox.backend.enums.CustomerType;
import com.zbox.backend.enums.ErrorCode;
import com.zbox.backend.exception.BusinessException;
import com.zbox.backend.mapper.CustomerMapper;
import com.zbox.backend.model.Customer;
import com.zbox.backend.model.CustomerAuditLog;
import com.zbox.backend.model.Usuario;
import com.zbox.backend.repository.CustomerAuditLogRepository;
import com.zbox.backend.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    private static final Long ID = 1L;
    private static final String LOGIN = "admin";

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CustomerMapper customerMapper;

    @Mock
    private UsuarioService usuarioService;

    @Mock
    private CustomerAuditLogRepository customerAuditLogRepository;

    @InjectMocks
    private CustomerService customerService;

    // ---------------------------------------------------------------
    // MASSA DE TESTE (metodos auxiliares)
    // ---------------------------------------------------------------

    private Customer montarCliente(CustomerStatus status) {
        Customer customer = new Customer();
        customer.setName("Joao Silva");
        customer.setType(CustomerType.PERSON);
        customer.setStatus(status);
        customer.setCreatedAt(Instant.now());
        customer.setUpdatedAt(Instant.now());
        return customer;
    }

    private CustomerRequest montarRequestIgualAo(Customer customer) {
        CustomerRequest request = new CustomerRequest();
        request.setName(customer.getName());
        request.setType(customer.getType());
        return request;
    }

    private Usuario montarUsuario() {
        Usuario usuario = new Usuario();
        usuario.setUsuario(LOGIN);
        usuario.setName("Admin");
        return usuario;
    }

    private void prepararBusca(Customer customer) {
        when(customerRepository.findById(ID)).thenReturn(Optional.of(customer));
    }

    private void prepararSave() {
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void prepararUsuario() {
        when(usuarioService.buscarPorUsuario(LOGIN)).thenReturn(montarUsuario());
    }

    private void assertErro(ErrorCode esperado, Runnable acao) {
        BusinessException exception = assertThrows(BusinessException.class, acao::run);
        assertEquals(esperado, exception.getErrorCode());
    }

    // ---------------------------------------------------------------
    // create
    // ---------------------------------------------------------------

    @Test
    void create_valido_criaClienteAtivoEGravaLog() {
        CustomerRequest request = new CustomerRequest();
        Customer novo = new Customer();
        when(customerMapper.toEntity(request)).thenReturn(novo);
        prepararSave();
        prepararUsuario();

        customerService.create(request, LOGIN);

        assertEquals(CustomerStatus.ACTIVE, novo.getStatus());
        assertNotNull(novo.getCreatedAt());
        assertNotNull(novo.getUpdatedAt());

        ArgumentCaptor<CustomerAuditLog> captor = ArgumentCaptor.forClass(CustomerAuditLog.class);
        verify(customerAuditLogRepository).save(captor.capture());
        assertEquals(CustomerAction.CREATED, captor.getValue().getAction());
        assertEquals("Admin", captor.getValue().getUserName());
    }

    // ---------------------------------------------------------------
    // findById
    // ---------------------------------------------------------------

    @Test
    void findById_existente_devolveResponseDoMapper() {
        Customer customer = montarCliente(CustomerStatus.ACTIVE);
        CustomerResponse esperado = mock(CustomerResponse.class);
        prepararBusca(customer);
        when(customerMapper.toResponse(customer)).thenReturn(esperado);

        CustomerResponse resultado = customerService.findById(ID);

        assertSame(esperado, resultado);
    }

    @Test
    void findById_inexistente_lancaErro() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertErro(ErrorCode.CUSTOMER_NOT_FOUND, () -> customerService.findById(99L));
    }

    // ---------------------------------------------------------------
    // update
    // ---------------------------------------------------------------

    @Test
    void update_mudandoNome_gravaLogComCampoAlterado() {
        Customer customer = montarCliente(CustomerStatus.ACTIVE);
        CustomerRequest request = montarRequestIgualAo(customer);
        request.setName("Maria Souza");
        prepararBusca(customer);
        prepararSave();
        prepararUsuario();

        customerService.update(ID, request, LOGIN);

        ArgumentCaptor<CustomerAuditLog> captor = ArgumentCaptor.forClass(CustomerAuditLog.class);
        verify(customerAuditLogRepository).save(captor.capture());
        assertEquals(CustomerAction.UPDATED, captor.getValue().getAction());
        assertEquals("name", captor.getValue().getChangedFields());
    }

    @Test
    void update_semMudanca_naoGravaLog() {
        Customer customer = montarCliente(CustomerStatus.ACTIVE);
        CustomerRequest request = montarRequestIgualAo(customer);
        prepararBusca(customer);
        prepararSave();

        customerService.update(ID, request, LOGIN);

        verify(customerAuditLogRepository, never()).save(any(CustomerAuditLog.class));
    }

    @Test
    void update_inexistente_lancaErro() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertErro(ErrorCode.CUSTOMER_NOT_FOUND, () -> customerService.update(99L, new CustomerRequest(), LOGIN));
    }

    // ---------------------------------------------------------------
    // deactivate
    // ---------------------------------------------------------------

    @Test
    void deactivate_ativo_viraInativoEGravaLog() {
        Customer customer = montarCliente(CustomerStatus.ACTIVE);
        prepararBusca(customer);
        prepararSave();
        prepararUsuario();

        customerService.deactivate(ID, LOGIN);

        assertEquals(CustomerStatus.INACTIVE, customer.getStatus());
        assertNotNull(customer.getDeactivatedAt());
        assertEquals("Admin", customer.getDeactivatedBy());

        ArgumentCaptor<CustomerAuditLog> captor = ArgumentCaptor.forClass(CustomerAuditLog.class);
        verify(customerAuditLogRepository).save(captor.capture());
        assertEquals(CustomerAction.DEACTIVATED, captor.getValue().getAction());
    }

    @Test
    void deactivate_jaInativo_lancaErro409() {
        Customer customer = montarCliente(CustomerStatus.INACTIVE);
        prepararBusca(customer);

        assertErro(ErrorCode.CUSTOMER_ALREADY_INACTIVE, () -> customerService.deactivate(ID, LOGIN));

        verify(customerRepository, never()).save(any(Customer.class));
        verify(customerAuditLogRepository, never()).save(any(CustomerAuditLog.class));
    }

    @Test
    void deactivate_inexistente_lancaErro() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertErro(ErrorCode.CUSTOMER_NOT_FOUND, () -> customerService.deactivate(99L, LOGIN));
    }

    // ---------------------------------------------------------------
    // activate
    // ---------------------------------------------------------------

    @Test
    void activate_inativo_viraAtivoELimpaDadosDeDesativacao() {
        Customer customer = montarCliente(CustomerStatus.INACTIVE);
        customer.setDeactivatedAt(Instant.now());
        customer.setDeactivatedBy("Admin");
        prepararBusca(customer);
        prepararSave();
        prepararUsuario();

        customerService.activate(ID, LOGIN);

        assertEquals(CustomerStatus.ACTIVE, customer.getStatus());
        assertNull(customer.getDeactivatedAt());
        assertNull(customer.getDeactivatedBy());

        ArgumentCaptor<CustomerAuditLog> captor = ArgumentCaptor.forClass(CustomerAuditLog.class);
        verify(customerAuditLogRepository).save(captor.capture());
        assertEquals(CustomerAction.ACTIVATED, captor.getValue().getAction());
    }

    @Test
    void activate_jaAtivo_lancaErro409() {
        Customer customer = montarCliente(CustomerStatus.ACTIVE);
        prepararBusca(customer);

        assertErro(ErrorCode.CUSTOMER_ALREADY_ACTIVE, () -> customerService.activate(ID, LOGIN));

        verify(customerRepository, never()).save(any(Customer.class));
        verify(customerAuditLogRepository, never()).save(any(CustomerAuditLog.class));
    }

    // ---------------------------------------------------------------
    // findAll
    // ---------------------------------------------------------------

    @Test
    void findAll_pageNegativo_lancaErro() {
        assertErro(ErrorCode.INVALID_PARAMETER, () -> customerService.findAll(null, "ALL", null, -1, 10));
    }

    @Test
    void findAll_statusInvalido_lancaErro() {
        assertErro(ErrorCode.INVALID_PARAMETER, () -> customerService.findAll(null, "XPTO", null, 0, 10));
    }

    @Test
    void findAll_sizeZero_lancaErro() {
        assertErro(ErrorCode.INVALID_PARAMETER, () -> customerService.findAll(null, "ALL", null, 0, 0));
    }

    @Test
    void findAll_buscaCurta_ignoraFiltroDeBusca() {
        when(customerRepository.search(isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<Customer>(List.of()));

        PageResponse<CustomerSummaryResponse> resultado = customerService.findAll("a", "ALL", null, 0, 10);

        assertEquals(0L, resultado.getTotalElements());
        verify(customerRepository).search(isNull(), isNull(), isNull(), any(Pageable.class));
    }

    @Test
    void findAll_sizeMaiorQue100_limitaEm100() {
        when(customerRepository.search(isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<Customer>(List.of()));

        customerService.findAll(null, "ALL", null, 0, 500);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(customerRepository).search(isNull(), isNull(), isNull(), captor.capture());
        assertEquals(100, captor.getValue().getPageSize());
    }

    // ---------------------------------------------------------------
    // getHistory
    // ---------------------------------------------------------------

    @Test
    void getHistory_inexistente_lancaErro() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertErro(ErrorCode.CUSTOMER_NOT_FOUND, () -> customerService.getHistory(99L));
    }

    @Test
    void getHistory_comLogs_devolveUmItemPorLog() {
        prepararBusca(montarCliente(CustomerStatus.ACTIVE));
        CustomerAuditLog log1 = new CustomerAuditLog();
        CustomerAuditLog log2 = new CustomerAuditLog();
        when(customerAuditLogRepository.findByCustomerIdOrderByCreatedAtDesc(ID)).thenReturn(List.of(log1, log2));
        when(customerMapper.toHistoryResponse(any(CustomerAuditLog.class))).thenReturn(mock(CustomerHistoryResponse.class));

        List<CustomerHistoryResponse> historico = customerService.getHistory(ID);

        assertEquals(2, historico.size());
    }

    // ---------------------------------------------------------------
    // findDuplicates
    // ---------------------------------------------------------------

    @Test
    void findDuplicates_semTelefoneEWhatsapp_devolveListaVaziaSemConsultar() {
        List<CustomerSummaryResponse> resultado = customerService.findDuplicates("  ", null, null);

        assertTrue(resultado.isEmpty());
        verify(customerRepository, never()).findDuplicates(any(), any());
    }

    @Test
    void findDuplicates_comTelefone_devolveClientesEncontrados() {
        Customer existente = montarCliente(CustomerStatus.ACTIVE);
        when(customerRepository.findDuplicates(List.of("11999999999"), null)).thenReturn(List.of(existente));
        when(customerMapper.toSummary(existente)).thenReturn(mock(CustomerSummaryResponse.class));

        List<CustomerSummaryResponse> resultado = customerService.findDuplicates("11999999999", null, null);

        assertEquals(1, resultado.size());
    }
}