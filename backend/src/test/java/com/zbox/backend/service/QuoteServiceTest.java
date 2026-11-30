package com.zbox.backend.service;

import com.zbox.backend.dto.QuoteApproveRequest;
import com.zbox.backend.dto.QuoteCancelRequest;
import com.zbox.backend.dto.QuoteCreateRequest;
import com.zbox.backend.dto.QuoteDispatchRequest;
import com.zbox.backend.dto.QuoteItemRequest;
import com.zbox.backend.dto.QuoteRejectRequest;
import com.zbox.backend.dto.QuoteUpdateRequest;
import com.zbox.backend.dto.QuoteVersionRequest;
import com.zbox.backend.enums.ApprovalMethod;
import com.zbox.backend.enums.ChargeType;
import com.zbox.backend.enums.CustomerStatus;
import com.zbox.backend.enums.DiscountType;
import com.zbox.backend.enums.DispatchChannel;
import com.zbox.backend.enums.ErrorCode;
import com.zbox.backend.enums.QuoteStatus;
import com.zbox.backend.enums.RejectionReason;
import com.zbox.backend.exception.BusinessException;
import com.zbox.backend.mapper.QuoteMapper;
import com.zbox.backend.model.AuditLog;
import com.zbox.backend.model.Customer;
import com.zbox.backend.model.Quote;
import com.zbox.backend.model.QuoteItem;
import com.zbox.backend.model.Usuario;
import com.zbox.backend.repository.AuditLogRepository;
import com.zbox.backend.repository.CustomerRepository;
import com.zbox.backend.repository.QuoteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuoteServiceTest {

    private static final Long ID = 1L;
    private static final String LOGIN = "admin";
    private static final String NUMERO = "000001";

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private NumberSequenceService numberSequenceService;

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private QuoteMapper quoteMapper;

    @Mock
    private UsuarioService usuarioService;

    @InjectMocks
    private QuoteService quoteService;

    private Customer montarCliente(CustomerStatus status) {
        Customer customer = new Customer();
        customer.setName("Cliente Teste");
        customer.setStatus(status);
        return customer;
    }

    private QuoteItem montarItem() {
        QuoteItem item = new QuoteItem();
        item.setDescription("Janela de correr");
        item.setChargeType(ChargeType.UNIT);
        item.setQuantity(1);
        item.setUnit("un");
        item.setUnitPriceCents(10000);
        item.setSubtotalCents(10000);
        return item;
    }

    private Quote montarQuote(QuoteStatus status) {
        Quote quote = new Quote();
        quote.setId(ID);
        quote.setNumber(NUMERO);
        quote.setVersion(1);
        quote.setStatus(status);
        quote.setCustomer(montarCliente(CustomerStatus.ACTIVE));
        quote.setSubtotalCents(10000);
        quote.setTotalCents(10000);
        quote.setCreatedAt(Instant.now());
        quote.addItem(montarItem());
        return quote;
    }

    private Usuario montarUsuario() {
        Usuario usuario = new Usuario();
        usuario.setUsuario(LOGIN);
        usuario.setName("Admin");
        return usuario;
    }

    // Ensina so a busca (usado nos testes de erro)
    private void prepararBusca(Quote quote) {
        when(quoteRepository.findById(ID)).thenReturn(Optional.of(quote));
    }

    // Ensina a resposta montada por buildResponse
    private void prepararResposta(Quote quote) {
        when(quoteRepository.findByNumberOrderByVersionAsc(NUMERO)).thenReturn(List.of(quote));
    }

    // Ensina tudo que o caminho feliz usa (busca, save, resposta e usuario do log)
    private void prepararMocksDeSucesso(Quote quote) {
        prepararBusca(quote);
        prepararResposta(quote);
        when(quoteRepository.save(any(Quote.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(usuarioService.buscarPorUsuario(LOGIN)).thenReturn(montarUsuario());
    }

    private void assertErro(ErrorCode esperado, Runnable acao) {
        BusinessException exception = assertThrows(BusinessException.class, acao::run);
        assertEquals(esperado, exception.getErrorCode());
    }

    @Test
    void confirm_draftComItens_viraConfirmed() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        prepararMocksDeSucesso(quote);

        quoteService.confirm(ID, LOGIN);

        assertEquals(QuoteStatus.CONFIRMED, quote.getStatus());
        assertNotNull(quote.getConfirmedAt());
        verify(quoteRepository).save(quote);
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void confirm_jaConfirmed_nadaMuda() {
        Quote quote = montarQuote(QuoteStatus.CONFIRMED);
        prepararBusca(quote);
        prepararResposta(quote);

        quoteService.confirm(ID, LOGIN);

        assertEquals(QuoteStatus.CONFIRMED, quote.getStatus());
        verify(quoteRepository, never()).save(any(Quote.class));
        verify(auditLogRepository, never()).save(any(AuditLog.class));
    }

    @Test
    void confirm_semItens_lancaErro422() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        quote.getItems().clear();
        prepararBusca(quote);

        assertErro(ErrorCode.QUOTE_CANNOT_BE_CONFIRMED, () -> quoteService.confirm(ID, LOGIN));

        assertEquals(QuoteStatus.DRAFT, quote.getStatus());
        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void confirm_totalZero_lancaErro() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        quote.setTotalCents(0);
        prepararBusca(quote);

        assertErro(ErrorCode.QUOTE_CANNOT_BE_CONFIRMED, () -> quoteService.confirm(ID, LOGIN));

        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void confirm_clienteInativo_lancaErro() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        quote.setCustomer(montarCliente(CustomerStatus.INACTIVE));
        prepararBusca(quote);

        assertErro(ErrorCode.QUOTE_CANNOT_BE_CONFIRMED, () -> quoteService.confirm(ID, LOGIN));

        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void confirm_sent_lancaErro409() {
        Quote quote = montarQuote(QuoteStatus.SENT);
        prepararBusca(quote);

        assertErro(ErrorCode.INVALID_QUOTE_STATUS_TRANSITION, () -> quoteService.confirm(ID, LOGIN));

        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void confirm_inexistente_lancaErro() {
        when(quoteRepository.findById(99L)).thenReturn(Optional.empty());

        assertErro(ErrorCode.QUOTE_NOT_FOUND, () -> quoteService.confirm(99L, LOGIN));
    }

    @Test
    void dispatch_confirmed_viraSent() {
        Quote quote = montarQuote(QuoteStatus.CONFIRMED);
        prepararMocksDeSucesso(quote);
        QuoteDispatchRequest request = new QuoteDispatchRequest();
        request.setChannel(DispatchChannel.PDF);

        quoteService.dispatch(ID, request, LOGIN);

        assertEquals(QuoteStatus.SENT, quote.getStatus());
        assertNotNull(quote.getSentAt());

        ArgumentCaptor<AuditLog> logCaptor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(logCaptor.capture());
        assertEquals("DISPATCHED", logCaptor.getValue().getAction());
        assertEquals("PDF", logCaptor.getValue().getDetail());
    }

    @Test
    void dispatch_sent_continuaSent() {
        Quote quote = montarQuote(QuoteStatus.SENT);
        Instant envioOriginal = Instant.parse("2026-01-01T10:00:00Z");
        quote.setSentAt(envioOriginal);
        prepararMocksDeSucesso(quote);
        QuoteDispatchRequest request = new QuoteDispatchRequest();
        request.setChannel(DispatchChannel.WHATSAPP);

        quoteService.dispatch(ID, request, LOGIN);

        assertEquals(QuoteStatus.SENT, quote.getStatus());
        assertEquals(envioOriginal, quote.getSentAt());
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void dispatch_draft_lancaErro409() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        prepararBusca(quote);
        QuoteDispatchRequest request = new QuoteDispatchRequest();
        request.setChannel(DispatchChannel.PDF);

        assertErro(ErrorCode.INVALID_QUOTE_STATUS_TRANSITION, () -> quoteService.dispatch(ID, request, LOGIN));

        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void approve_sent_viraApproved() {
        Quote quote = montarQuote(QuoteStatus.SENT);
        prepararMocksDeSucesso(quote);
        QuoteApproveRequest request = new QuoteApproveRequest();
        request.setMethod(ApprovalMethod.PHONE);

        quoteService.approve(ID, request, LOGIN);

        assertEquals(QuoteStatus.APPROVED, quote.getStatus());
        assertEquals(ApprovalMethod.PHONE, quote.getApprovalMethod());
        assertNotNull(quote.getDecidedAt());
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void approve_draft_lancaErro409() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        prepararBusca(quote);
        QuoteApproveRequest request = new QuoteApproveRequest();
        request.setMethod(ApprovalMethod.PHONE);

        assertErro(ErrorCode.INVALID_QUOTE_STATUS_TRANSITION, () -> quoteService.approve(ID, request, LOGIN));

        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void reject_sent_viraRejected() {
        Quote quote = montarQuote(QuoteStatus.SENT);
        prepararMocksDeSucesso(quote);
        QuoteRejectRequest request = new QuoteRejectRequest();
        request.setReason(RejectionReason.PRICE);
        request.setNote("Achou caro");

        quoteService.reject(ID, request, LOGIN);

        assertEquals(QuoteStatus.REJECTED, quote.getStatus());
        assertEquals(RejectionReason.PRICE, quote.getRejectionReason());
        assertEquals("Achou caro", quote.getDecisionNote());
        assertNotNull(quote.getDecidedAt());
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void reject_confirmed_lancaErro409() {
        Quote quote = montarQuote(QuoteStatus.CONFIRMED);
        prepararBusca(quote);
        QuoteRejectRequest request = new QuoteRejectRequest();
        request.setReason(RejectionReason.PRICE);

        assertErro(ErrorCode.INVALID_QUOTE_STATUS_TRANSITION, () -> quoteService.reject(ID, request, LOGIN));

        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void cancel_draft_viraCanceled() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        prepararMocksDeSucesso(quote);
        QuoteCancelRequest request = new QuoteCancelRequest();
        request.setReason("Cliente desistiu");

        quoteService.cancel(ID, request, LOGIN);

        assertEquals(QuoteStatus.CANCELED, quote.getStatus());
        assertEquals("Cliente desistiu", quote.getDecisionNote());
        assertNotNull(quote.getDecidedAt());
    }

    @Test
    void cancel_confirmed_viraCanceled() {
        Quote quote = montarQuote(QuoteStatus.CONFIRMED);
        prepararMocksDeSucesso(quote);
        QuoteCancelRequest request = new QuoteCancelRequest();
        request.setReason("Cliente desistiu");

        quoteService.cancel(ID, request, LOGIN);

        assertEquals(QuoteStatus.CANCELED, quote.getStatus());
    }

    @Test
    void cancel_sent_viraCanceled() {
        Quote quote = montarQuote(QuoteStatus.SENT);
        prepararMocksDeSucesso(quote);
        QuoteCancelRequest request = new QuoteCancelRequest();
        request.setReason("Cliente desistiu");

        quoteService.cancel(ID, request, LOGIN);

        assertEquals(QuoteStatus.CANCELED, quote.getStatus());
    }

    @Test
    void cancel_approved_lancaErro409() {
        Quote quote = montarQuote(QuoteStatus.APPROVED);
        prepararBusca(quote);
        QuoteCancelRequest request = new QuoteCancelRequest();
        request.setReason("Cliente desistiu");

        assertErro(ErrorCode.INVALID_QUOTE_STATUS_TRANSITION, () -> quoteService.cancel(ID, request, LOGIN));

        assertEquals(QuoteStatus.APPROVED, quote.getStatus());
        verify(quoteRepository, never()).save(any(Quote.class));
    }

    private QuoteItemRequest montarItemRequestUnit() {
        QuoteItemRequest item = new QuoteItemRequest();
        item.setDescription("Janela de correr");
        item.setChargeType(ChargeType.UNIT);
        item.setQuantity(2);
        item.setUnit("un");
        item.setUnitPriceCents(50000L);
        return item;
    }

    private QuoteUpdateRequest montarUpdateRequest(QuoteItemRequest item) {
        QuoteUpdateRequest request = new QuoteUpdateRequest();
        request.setItems(List.of(item));
        request.setPaymentTerms("50% entrada e 50% na entrega");
        request.setNotes("Obra no centro");
        return request;
    }

    @Test
    void update_draftItemUnit_calculaSubtotalETotal() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        prepararMocksDeSucesso(quote);
        QuoteUpdateRequest request = montarUpdateRequest(montarItemRequestUnit());

        quoteService.update(ID, request, LOGIN);

        assertEquals(1, quote.getItems().size());
        assertEquals(100000L, quote.getItems().get(0).getSubtotalCents());
        assertEquals(100000L, quote.getSubtotalCents());
        assertEquals(0L, quote.getDiscountCents());
        assertEquals(100000L, quote.getTotalCents());
        assertEquals("Obra no centro", quote.getNotes());
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void update_draftComDescontoPercentual_calculaDesconto() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        prepararMocksDeSucesso(quote);
        QuoteUpdateRequest request = montarUpdateRequest(montarItemRequestUnit());
        request.setDiscountType(DiscountType.PERCENT);
        request.setDiscountValue(1000L); // 10,00%

        quoteService.update(ID, request, LOGIN);

        assertEquals(100000L, quote.getSubtotalCents());
        assertEquals(10000L, quote.getDiscountCents());
        assertEquals(90000L, quote.getTotalCents());
        assertEquals(DiscountType.PERCENT, quote.getDiscountType());
    }

    @Test
    void update_areaSemLarguraAltura_lancaValidationError() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        prepararBusca(quote);
        QuoteItemRequest item = montarItemRequestUnit();
        item.setChargeType(ChargeType.AREA);
        item.setWidthCm(null);
        item.setHeightCm(null);
        QuoteUpdateRequest request = montarUpdateRequest(item);

        assertErro(ErrorCode.VALIDATION_ERROR, () -> quoteService.update(ID, request, LOGIN));

        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void update_confirmed_lancaQuoteNotEditable() {
        Quote quote = montarQuote(QuoteStatus.CONFIRMED);
        prepararBusca(quote);
        QuoteUpdateRequest request = montarUpdateRequest(montarItemRequestUnit());

        assertErro(ErrorCode.QUOTE_NOT_EDITABLE, () -> quoteService.update(ID, request, LOGIN));

        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void backToDraft_confirmed_viraDraft() {
        Quote quote = montarQuote(QuoteStatus.CONFIRMED);
        quote.setConfirmedAt(Instant.now());
        prepararMocksDeSucesso(quote);

        quoteService.backToDraft(ID, LOGIN);

        assertEquals(QuoteStatus.DRAFT, quote.getStatus());
        assertNull(quote.getConfirmedAt());
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void backToDraft_sent_lancaErro409() {
        Quote quote = montarQuote(QuoteStatus.SENT);
        prepararBusca(quote);

        assertErro(ErrorCode.INVALID_QUOTE_STATUS_TRANSITION, () -> quoteService.backToDraft(ID, LOGIN));

        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void createVersion_sent_criaVersao2EMarcaAntigaSuperseded() {
        Quote antigo = montarQuote(QuoteStatus.SENT);
        prepararMocksDeSucesso(antigo);
        QuoteVersionRequest request = new QuoteVersionRequest();
        request.setReason("Cliente pediu novo prazo");

        quoteService.createVersion(ID, request, LOGIN);

        assertEquals(QuoteStatus.SUPERSEDED, antigo.getStatus());

        ArgumentCaptor<Quote> captor = ArgumentCaptor.forClass(Quote.class);
        verify(quoteRepository, times(2)).save(captor.capture());
        Quote novo = captor.getAllValues().get(1);

        assertEquals(NUMERO, novo.getNumber());
        assertEquals(2, novo.getVersion());
        assertEquals(QuoteStatus.DRAFT, novo.getStatus());
        assertEquals("Cliente pediu novo prazo", novo.getVersionReason());
        assertEquals(antigo.getTotalCents(), novo.getTotalCents());
        assertEquals(1, novo.getItems().size());
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void createVersion_rejected_criaVersao2() {
        Quote antigo = montarQuote(QuoteStatus.REJECTED);
        prepararMocksDeSucesso(antigo);
        QuoteVersionRequest request = new QuoteVersionRequest();
        request.setReason("Novo preco");

        quoteService.createVersion(ID, request, LOGIN);

        assertEquals(QuoteStatus.SUPERSEDED, antigo.getStatus());
        ArgumentCaptor<Quote> captor = ArgumentCaptor.forClass(Quote.class);
        verify(quoteRepository, times(2)).save(captor.capture());
        assertEquals(2, captor.getAllValues().get(1).getVersion());
    }

    @Test
    void createVersion_draft_lancaErro409() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        prepararBusca(quote);
        QuoteVersionRequest request = new QuoteVersionRequest();
        request.setReason("Motivo");

        assertErro(ErrorCode.INVALID_QUOTE_STATUS_TRANSITION, () -> quoteService.createVersion(ID, request, LOGIN));

        assertEquals(QuoteStatus.DRAFT, quote.getStatus());
        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void createVersion_requestNulo_semMotivo() {
        Quote antigo = montarQuote(QuoteStatus.SENT);
        prepararMocksDeSucesso(antigo);

        quoteService.createVersion(ID, null, LOGIN);

        ArgumentCaptor<Quote> captor = ArgumentCaptor.forClass(Quote.class);
        verify(quoteRepository, times(2)).save(captor.capture());
        assertNull(captor.getAllValues().get(1).getVersionReason());
    }

    @Test
    void create_valido_criaDraftVersao1Total0() {
        Customer cliente = montarCliente(CustomerStatus.ACTIVE);
        when(customerRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(numberSequenceService.next("QUOTE")).thenReturn(NUMERO);
        when(quoteRepository.save(any(Quote.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(usuarioService.buscarPorUsuario(LOGIN)).thenReturn(montarUsuario());
        QuoteCreateRequest request = new QuoteCreateRequest();
        request.setCustomerId(10L);

        quoteService.create(request, LOGIN);

        ArgumentCaptor<Quote> captor = ArgumentCaptor.forClass(Quote.class);
        verify(quoteRepository).save(captor.capture());
        Quote criado = captor.getValue();

        assertEquals(NUMERO, criado.getNumber());
        assertEquals(1, criado.getVersion());
        assertEquals(QuoteStatus.DRAFT, criado.getStatus());
        assertEquals(cliente, criado.getCustomer());
        assertEquals(0L, criado.getTotalCents());

        ArgumentCaptor<AuditLog> logCaptor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(logCaptor.capture());
        assertEquals("CREATED", logCaptor.getValue().getAction());
    }

    @Test
    void create_clienteInexistente_lancaErro() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());
        QuoteCreateRequest request = new QuoteCreateRequest();
        request.setCustomerId(99L);

        assertErro(ErrorCode.CUSTOMER_NOT_FOUND, () -> quoteService.create(request, LOGIN));

        verify(numberSequenceService, never()).next(any());
        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void create_clienteInativo_lancaErro() {
        when(customerRepository.findById(10L)).thenReturn(Optional.of(montarCliente(CustomerStatus.INACTIVE)));
        QuoteCreateRequest request = new QuoteCreateRequest();
        request.setCustomerId(10L);

        assertErro(ErrorCode.CUSTOMER_INACTIVE, () -> quoteService.create(request, LOGIN));

        verify(numberSequenceService, never()).next(any());
        verify(quoteRepository, never()).save(any(Quote.class));
    }

    @Test
    void findById_versaoInexistente_lancaErro() {
        Quote quote = montarQuote(QuoteStatus.DRAFT);
        prepararBusca(quote);
        prepararResposta(quote);

        assertErro(ErrorCode.QUOTE_VERSION_NOT_FOUND, () -> quoteService.findById(ID, 9));
    }

    @Test
    void findById_inexistente_lancaErro() {
        when(quoteRepository.findById(99L)).thenReturn(Optional.empty());

        assertErro(ErrorCode.QUOTE_NOT_FOUND, () -> quoteService.findById(99L, null));
    }

    @Test
    void findAll_pageNegativo_lancaErro() {
        assertErro(ErrorCode.INVALID_PARAMETER, () -> quoteService.findAll(null, null, null, null, -1, 10));
    }

    @Test
    void findAll_sizeZero_lancaErro() {
        assertErro(ErrorCode.INVALID_PARAMETER, () -> quoteService.findAll(null, null, null, null, 0, 0));
    }

    @Test
    void findAll_statusInvalido_lancaErro() {
        assertErro(ErrorCode.INVALID_PARAMETER, () -> quoteService.findAll(null, "XPTO", null, null, 0, 10));
    }

    @Test
    void findAll_statusSuperseded_lancaErro() {
        assertErro(ErrorCode.INVALID_PARAMETER, () -> quoteService.findAll(null, "SUPERSEDED", null, null, 0, 10));
    }

    @Test
    void findAll_periodoInvalido_lancaErro() {
        assertErro(ErrorCode.INVALID_PARAMETER, () -> quoteService.findAll(null, null, "LAST_7", null, 0, 10));
    }

    @Test
    void counts_somaTotalEZeraStatusSemOrcamento() {
        List<Object[]> linhas = new ArrayList<>();
        linhas.add(new Object[]{QuoteStatus.DRAFT, 2L});
        linhas.add(new Object[]{QuoteStatus.SENT, 3L});
        when(quoteRepository.countByStatus(QuoteStatus.SUPERSEDED)).thenReturn(linhas);

        Map<String, Long> counts = quoteService.counts();

        assertEquals(5L, counts.get("ALL"));
        assertEquals(2L, counts.get("DRAFT"));
        assertEquals(3L, counts.get("SENT"));
        assertEquals(0L, counts.get("APPROVED"));
    }
}