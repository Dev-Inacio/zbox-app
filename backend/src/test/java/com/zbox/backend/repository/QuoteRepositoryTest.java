package com.zbox.backend.repository;

import com.zbox.backend.enums.CustomerStatus;
import com.zbox.backend.enums.CustomerType;
import com.zbox.backend.enums.QuoteStatus;
import com.zbox.backend.model.Customer;
import com.zbox.backend.model.Quote;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
class QuoteRepositoryTest {

    private static final Pageable PAGINA = PageRequest.of(0, 10);

    @Autowired
    private QuoteRepository quoteRepository;

    @Autowired
    private CustomerRepository customerRepository;

    // ---------------------------------------------------------------
    // MASSA DE TESTE
    // ---------------------------------------------------------------

    private Customer salvarCliente(String nome) {
        Customer customer = new Customer();
        customer.setName(nome);
        customer.setType(CustomerType.PERSON);
        customer.setStatus(CustomerStatus.ACTIVE);
        customer.setCreatedAt(Instant.now());
        customer.setUpdatedAt(Instant.now());
        return customerRepository.save(customer);
    }

    private Quote salvarOrcamento(String numero, int versao, QuoteStatus status, Customer cliente, Instant criadoEm) {
        Quote quote = new Quote();
        quote.setNumber(numero);
        quote.setVersion(versao);
        quote.setStatus(status);
        quote.setCustomer(cliente);
        quote.setSubtotalCents(10000);
        quote.setDiscountCents(0);
        quote.setTotalCents(10000);
        quote.setCreatedAt(criadoEm);
        return quoteRepository.save(quote);
    }

    private Quote salvarOrcamentoDeHoje(String numero, QuoteStatus status, Customer cliente) {
        return salvarOrcamento(numero, 1, status, cliente, Instant.now());
    }

    private Page<Quote> buscarTodos(String search, QuoteStatus status, Long customerId, Instant since) {
        return quoteRepository.search(search, status, customerId, since, QuoteStatus.SUPERSEDED, PAGINA);
    }

    // ---------------------------------------------------------------
    // findByNumberOrderByVersionAsc
    // ---------------------------------------------------------------

    @Test
    void findByNumber_devolveAsVersoesEmOrdemCrescente() {
        Customer cliente = salvarCliente("Maria Silva");
        salvarOrcamento("000001", 2, QuoteStatus.DRAFT, cliente, Instant.now());
        salvarOrcamento("000001", 1, QuoteStatus.SUPERSEDED, cliente, Instant.now());
        salvarOrcamento("000002", 1, QuoteStatus.DRAFT, cliente, Instant.now());

        List<Quote> versoes = quoteRepository.findByNumberOrderByVersionAsc("000001");

        assertEquals(2, versoes.size());
        assertEquals(1, versoes.get(0).getVersion());
        assertEquals(2, versoes.get(1).getVersion());
    }

    @Test
    void findByNumber_numeroInexistente_devolveListaVazia() {
        assertTrue(quoteRepository.findByNumberOrderByVersionAsc("999999").isEmpty());
    }

    // ---------------------------------------------------------------
    // search
    // ---------------------------------------------------------------

    @Test
    void search_semFiltros_devolveTodosMenosSuperseded() {
        Customer cliente = salvarCliente("Maria Silva");
        salvarOrcamentoDeHoje("000001", QuoteStatus.DRAFT, cliente);
        salvarOrcamentoDeHoje("000002", QuoteStatus.SENT, cliente);
        salvarOrcamentoDeHoje("000003", QuoteStatus.SUPERSEDED, cliente);

        Page<Quote> resultado = buscarTodos(null, null, null, Instant.EPOCH);

        assertEquals(2, resultado.getTotalElements());
    }

    @Test
    void search_porNumero_encontraOOrcamento() {
        Customer cliente = salvarCliente("Maria Silva");
        salvarOrcamentoDeHoje("000001", QuoteStatus.DRAFT, cliente);
        salvarOrcamentoDeHoje("000002", QuoteStatus.DRAFT, cliente);

        Page<Quote> resultado = buscarTodos("000002", null, null, Instant.EPOCH);

        assertEquals(1, resultado.getTotalElements());
        assertEquals("000002", resultado.getContent().get(0).getNumber());
    }

    @Test
    void search_porNomeDoCliente_encontraOOrcamento() {
        salvarOrcamentoDeHoje("000001", QuoteStatus.DRAFT, salvarCliente("Maria Silva"));
        salvarOrcamentoDeHoje("000002", QuoteStatus.DRAFT, salvarCliente("Joao Souza"));

        Page<Quote> resultado = buscarTodos("Maria", null, null, Instant.EPOCH);

        assertEquals(1, resultado.getTotalElements());
        assertEquals("000001", resultado.getContent().get(0).getNumber());
    }

    @Test
    void search_porStatus_filtraPeloStatus() {
        Customer cliente = salvarCliente("Maria Silva");
        salvarOrcamentoDeHoje("000001", QuoteStatus.DRAFT, cliente);
        salvarOrcamentoDeHoje("000002", QuoteStatus.APPROVED, cliente);

        Page<Quote> resultado = buscarTodos(null, QuoteStatus.APPROVED, null, Instant.EPOCH);

        assertEquals(1, resultado.getTotalElements());
        assertEquals("000002", resultado.getContent().get(0).getNumber());
    }

    @Test
    void search_porCliente_filtraPeloIdDoCliente() {
        Customer maria = salvarCliente("Maria Silva");
        Customer joao = salvarCliente("Joao Souza");
        salvarOrcamentoDeHoje("000001", QuoteStatus.DRAFT, maria);
        salvarOrcamentoDeHoje("000002", QuoteStatus.DRAFT, joao);

        Page<Quote> resultado = buscarTodos(null, null, joao.getId(), Instant.EPOCH);

        assertEquals(1, resultado.getTotalElements());
        assertEquals("000002", resultado.getContent().get(0).getNumber());
    }

    @Test
    void search_porPeriodo_ignoraOrcamentosMaisAntigosQueOLimite() {
        Customer cliente = salvarCliente("Maria Silva");
        salvarOrcamento("000001", 1, QuoteStatus.DRAFT, cliente, Instant.now().minus(100, ChronoUnit.DAYS));
        salvarOrcamento("000002", 1, QuoteStatus.DRAFT, cliente, Instant.now());

        Page<Quote> ultimos30Dias = buscarTodos(null, null, null, Instant.now().minus(30, ChronoUnit.DAYS));
        Page<Quote> todoOPeriodo = buscarTodos(null, null, null, Instant.EPOCH);

        assertEquals(1, ultimos30Dias.getTotalElements());
        assertEquals("000002", ultimos30Dias.getContent().get(0).getNumber());
        assertEquals(2, todoOPeriodo.getTotalElements());
    }

    @Test
    void search_filtrosCombinados_aplicaTodosJuntos() {
        Customer maria = salvarCliente("Maria Silva");
        Customer joao = salvarCliente("Joao Souza");
        salvarOrcamentoDeHoje("000001", QuoteStatus.SENT, maria);
        salvarOrcamentoDeHoje("000002", QuoteStatus.DRAFT, maria);
        salvarOrcamentoDeHoje("000003", QuoteStatus.SENT, joao);

        Page<Quote> resultado = buscarTodos("Maria", QuoteStatus.SENT, maria.getId(), Instant.EPOCH);

        assertEquals(1, resultado.getTotalElements());
        assertEquals("000001", resultado.getContent().get(0).getNumber());
    }

    // ---------------------------------------------------------------
    // countByStatus
    // ---------------------------------------------------------------

    @Test
    void countByStatus_contaPorStatusEIgnoraSuperseded() {
        Customer cliente = salvarCliente("Maria Silva");
        salvarOrcamentoDeHoje("000001", QuoteStatus.DRAFT, cliente);
        salvarOrcamentoDeHoje("000002", QuoteStatus.DRAFT, cliente);
        salvarOrcamentoDeHoje("000003", QuoteStatus.SENT, cliente);
        salvarOrcamentoDeHoje("000004", QuoteStatus.SUPERSEDED, cliente);

        Map<QuoteStatus, Long> contagem = new HashMap<>();
        for (Object[] linha : quoteRepository.countByStatus(QuoteStatus.SUPERSEDED)) {
            contagem.put((QuoteStatus) linha[0], (Long) linha[1]);
        }

        assertEquals(2L, contagem.get(QuoteStatus.DRAFT));
        assertEquals(1L, contagem.get(QuoteStatus.SENT));
        assertEquals(2, contagem.size());
    }

    @Test
    void countByStatus_semOrcamentos_devolveListaVazia() {
        assertTrue(quoteRepository.countByStatus(QuoteStatus.SUPERSEDED).isEmpty());
    }
}
