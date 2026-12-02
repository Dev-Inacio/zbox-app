package com.zbox.backend.service;

import com.zbox.backend.model.NumberSequence;
import com.zbox.backend.repository.NumberSequenceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NumberSequenceServiceTest {

    @Mock
    private NumberSequenceRepository numberSequenceRepository;

    @InjectMocks
    private NumberSequenceService numberSequenceService;

    // ---------------------------------------------------------------
    // MASSA DE TESTE
    // ---------------------------------------------------------------

    private NumberSequence montarSequencia(String nome, long ultimoNumero) {
        NumberSequence sequence = new NumberSequence();
        sequence.setName(nome);
        sequence.setLastNumber(ultimoNumero);
        return sequence;
    }

    private NumberSequence capturarSequenciaSalva() {
        ArgumentCaptor<NumberSequence> captor = ArgumentCaptor.forClass(NumberSequence.class);
        verify(numberSequenceRepository).save(captor.capture());
        return captor.getValue();
    }

    // ---------------------------------------------------------------
    // next
    // ---------------------------------------------------------------

    @Test
    void next_sequenciaNova_comecaEm000001() {
        when(numberSequenceRepository.findByName("QUOTE")).thenReturn(Optional.empty());

        String numero = numberSequenceService.next("QUOTE");

        assertEquals("000001", numero);
        NumberSequence salva = capturarSequenciaSalva();
        assertEquals("QUOTE", salva.getName());
        assertEquals(1L, salva.getLastNumber());
    }

    @Test
    void next_sequenciaExistente_incrementaEmUm() {
        when(numberSequenceRepository.findByName("QUOTE")).thenReturn(Optional.of(montarSequencia("QUOTE", 41)));

        String numero = numberSequenceService.next("QUOTE");

        assertEquals("000042", numero);
        assertEquals(42L, capturarSequenciaSalva().getLastNumber());
    }

    @Test
    void next_completaComZerosAEsquerda() {
        when(numberSequenceRepository.findByName("QUOTE")).thenReturn(Optional.of(montarSequencia("QUOTE", 9)));

        assertEquals("000010", numberSequenceService.next("QUOTE"));
    }

    @Test
    void next_passaDe999999_naoCortaOsDigitos() {
        when(numberSequenceRepository.findByName("QUOTE")).thenReturn(Optional.of(montarSequencia("QUOTE", 999999)));

        assertEquals("1000000", numberSequenceService.next("QUOTE"));
    }

    @Test
    void next_usaONomeInformado() {
        when(numberSequenceRepository.findByName("ORDER")).thenReturn(Optional.empty());

        numberSequenceService.next("ORDER");

        verify(numberSequenceRepository).findByName("ORDER");
        assertEquals("ORDER", capturarSequenciaSalva().getName());
    }
}
