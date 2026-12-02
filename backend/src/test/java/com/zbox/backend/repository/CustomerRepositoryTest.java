package com.zbox.backend.repository;

import com.zbox.backend.enums.CustomerStatus;
import com.zbox.backend.enums.CustomerType;
import com.zbox.backend.model.Address;
import com.zbox.backend.model.Customer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
class CustomerRepositoryTest {

    private static final Pageable PAGINA = PageRequest.of(0, 10);

    @Autowired
    private CustomerRepository customerRepository;

    // ---------------------------------------------------------------
    // MASSA DE TESTE
    // ---------------------------------------------------------------

    private Customer salvarCliente(String nome, CustomerType tipo, CustomerStatus status, String telefone, String whatsapp, String cidade) {
        Customer customer = new Customer();
        customer.setName(nome);
        customer.setType(tipo);
        customer.setStatus(status);
        customer.setPhone(telefone);
        customer.setWhatsapp(whatsapp);
        customer.setCreatedAt(Instant.now());
        customer.setUpdatedAt(Instant.now());

        if (cidade != null) {
            Address address = new Address();
            address.setCity(cidade);
            customer.setAddress(address);
        }
        return customerRepository.save(customer);
    }

    private Customer salvarClienteSimples(String nome) {
        return salvarCliente(nome, CustomerType.PERSON, CustomerStatus.ACTIVE, null, null, null);
    }

    // ---------------------------------------------------------------
    // search
    // ---------------------------------------------------------------

    @Test
    void search_semFiltros_devolveTodos() {
        salvarClienteSimples("Maria Silva");
        salvarClienteSimples("Joao Souza");

        Page<Customer> resultado = customerRepository.search(null, null, null, PAGINA);

        assertEquals(2, resultado.getTotalElements());
    }

    @Test
    void search_porNome_encontraSoOQueContemOTexto() {
        salvarClienteSimples("Maria Silva");
        salvarClienteSimples("Joao Souza");

        Page<Customer> resultado = customerRepository.search("Maria", null, null, PAGINA);

        assertEquals(1, resultado.getTotalElements());
        assertEquals("Maria Silva", resultado.getContent().get(0).getName());
    }

    @Test
    void search_porTelefone_encontraOCliente() {
        salvarCliente("Maria Silva", CustomerType.PERSON, CustomerStatus.ACTIVE, "92988887777", null, null);
        salvarClienteSimples("Joao Souza");

        Page<Customer> resultado = customerRepository.search("8888", null, null, PAGINA);

        assertEquals(1, resultado.getTotalElements());
    }

    @Test
    void search_porWhatsapp_encontraOCliente() {
        salvarCliente("Maria Silva", CustomerType.PERSON, CustomerStatus.ACTIVE, null, "92977776666", null);
        salvarClienteSimples("Joao Souza");

        Page<Customer> resultado = customerRepository.search("7777", null, null, PAGINA);

        assertEquals(1, resultado.getTotalElements());
    }

    @Test
    void search_porCidade_encontraOCliente() {
        salvarCliente("Maria Silva", CustomerType.PERSON, CustomerStatus.ACTIVE, null, null, "Manaus");
        salvarClienteSimples("Joao Souza");

        Page<Customer> resultado = customerRepository.search("Manaus", null, null, PAGINA);

        assertEquals(1, resultado.getTotalElements());
        assertEquals("Maria Silva", resultado.getContent().get(0).getName());
    }

    @Test
    void search_porStatus_filtraAtivosEInativos() {
        salvarCliente("Ativo", CustomerType.PERSON, CustomerStatus.ACTIVE, null, null, null);
        salvarCliente("Inativo", CustomerType.PERSON, CustomerStatus.INACTIVE, null, null, null);

        Page<Customer> ativos = customerRepository.search(null, CustomerStatus.ACTIVE, null, PAGINA);
        Page<Customer> inativos = customerRepository.search(null, CustomerStatus.INACTIVE, null, PAGINA);

        assertEquals(1, ativos.getTotalElements());
        assertEquals("Ativo", ativos.getContent().get(0).getName());
        assertEquals(1, inativos.getTotalElements());
        assertEquals("Inativo", inativos.getContent().get(0).getName());
    }

    @Test
    void search_porTipo_filtraPessoaEEmpresa() {
        salvarCliente("Pessoa", CustomerType.PERSON, CustomerStatus.ACTIVE, null, null, null);
        salvarCliente("Empresa", CustomerType.COMPANY, CustomerStatus.ACTIVE, null, null, null);

        Page<Customer> empresas = customerRepository.search(null, null, CustomerType.COMPANY, PAGINA);

        assertEquals(1, empresas.getTotalElements());
        assertEquals("Empresa", empresas.getContent().get(0).getName());
    }

    @Test
    void search_semResultado_devolvePaginaVazia() {
        salvarClienteSimples("Maria Silva");

        Page<Customer> resultado = customerRepository.search("inexistente", null, null, PAGINA);

        assertEquals(0, resultado.getTotalElements());
    }

    @Test
    void search_respeitaOTamanhoDaPagina() {
        salvarClienteSimples("Cliente 1");
        salvarClienteSimples("Cliente 2");
        salvarClienteSimples("Cliente 3");

        Page<Customer> resultado = customerRepository.search(null, null, null, PageRequest.of(0, 2));

        assertEquals(2, resultado.getContent().size());
        assertEquals(3, resultado.getTotalElements());
        assertEquals(2, resultado.getTotalPages());
    }

    // ---------------------------------------------------------------
    // findDuplicates
    // ---------------------------------------------------------------

    @Test
    void findDuplicates_porTelefone_encontraOCliente() {
        salvarCliente("Maria Silva", CustomerType.PERSON, CustomerStatus.ACTIVE, "92988887777", null, null);
        salvarClienteSimples("Joao Souza");

        List<Customer> resultado = customerRepository.findDuplicates(List.of("92988887777"), null);

        assertEquals(1, resultado.size());
        assertEquals("Maria Silva", resultado.get(0).getName());
    }

    @Test
    void findDuplicates_porWhatsapp_encontraOCliente() {
        salvarCliente("Maria Silva", CustomerType.PERSON, CustomerStatus.ACTIVE, null, "92977776666", null);

        List<Customer> resultado = customerRepository.findDuplicates(List.of("92977776666"), null);

        assertEquals(1, resultado.size());
    }

    @Test
    void findDuplicates_numeroDoTelefoneIgualAoWhatsappDeOutro_encontra() {
        salvarCliente("Maria Silva", CustomerType.PERSON, CustomerStatus.ACTIVE, null, "92977776666", null);

        List<Customer> resultado = customerRepository.findDuplicates(List.of("92977776666", "92900000000"), null);

        assertEquals(1, resultado.size());
    }

    @Test
    void findDuplicates_ignoraOClienteExcluido() {
        Customer maria = salvarCliente("Maria Silva", CustomerType.PERSON, CustomerStatus.ACTIVE, "92988887777", null, null);

        List<Customer> resultado = customerRepository.findDuplicates(List.of("92988887777"), maria.getId());

        assertTrue(resultado.isEmpty());
    }

    @Test
    void findDuplicates_semCoincidencia_devolveListaVazia() {
        salvarCliente("Maria Silva", CustomerType.PERSON, CustomerStatus.ACTIVE, "92988887777", null, null);

        List<Customer> resultado = customerRepository.findDuplicates(List.of("92911112222"), null);

        assertTrue(resultado.isEmpty());
    }

    @Test
    void findDuplicates_devolveOrdenadoPorNome() {
        salvarCliente("Zeca", CustomerType.PERSON, CustomerStatus.ACTIVE, "92988887777", null, null);
        salvarCliente("Ana", CustomerType.PERSON, CustomerStatus.ACTIVE, "92988887777", null, null);

        List<Customer> resultado = customerRepository.findDuplicates(List.of("92988887777"), null);

        assertEquals(2, resultado.size());
        assertEquals("Ana", resultado.get(0).getName());
        assertEquals("Zeca", resultado.get(1).getName());
    }
}
