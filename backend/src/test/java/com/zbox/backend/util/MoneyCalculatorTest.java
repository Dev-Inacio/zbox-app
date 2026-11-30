package com.zbox.backend.util;

import com.zbox.backend.enums.ChargeType;
import com.zbox.backend.enums.DiscountType;
import com.zbox.backend.enums.ErrorCode;
import com.zbox.backend.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class MoneyCalculatorTest {

    @Test
    public void itemSubtotalAreaDuasPecas() {
        long resultado = MoneyCalculator.itemSubtotal(ChargeType.AREA, 2, 120, 100, 85000);
        assertEquals(204000L, resultado);
    }

    @Test
    public void itemSubtotalAreaArredondaParaBaixo() {
        long resultado = MoneyCalculator.itemSubtotal(ChargeType.AREA, 1, 50, 50, 85001);
        assertEquals(21250L, resultado);
    }

    @Test
    public void descontoPercentualETotal() {
        long resultado = MoneyCalculator.discount(354000, DiscountType.PERCENT, 500);
        assertEquals(17700L, resultado);

        long resultado2 = MoneyCalculator.total(354000, 17700);
        assertEquals(336300L, resultado2);
    }

    @Test
    public void descontoPercentualArredondaMetade() {
        long resultado = MoneyCalculator.discount(100, DiscountType.PERCENT, 1250);
        assertEquals(13L, resultado);
    }

    @Test
    public void descontoMaiorQueSubtotalLancaErro() {
        BusinessException exception = assertThrows(BusinessException.class, () -> MoneyCalculator.discount(300000, DiscountType.AMOUNT, 350000));
        assertEquals(ErrorCode.DISCOUNT_GREATER_THAN_SUBTOTAL, exception.getErrorCode());
    }

    @Test
    public void itemSubtotalUnitMultiplicaQuantidadePeloPreco() {
        long resultado = MoneyCalculator.itemSubtotal(ChargeType.UNIT, 3, null, null, 25000);
        assertEquals(75000L, resultado);
    }

    @Test
    public void itemSubtotalUnitIgnoraLarguraEAltura() {
        long resultado = MoneyCalculator.itemSubtotal(ChargeType.UNIT, 2, 120, 100, 10000);
        assertEquals(20000L, resultado);
    }

    @Test
    public void itemSubtotalAreaSemLarguraLancaErro() {
        assertThrows(IllegalArgumentException.class, () -> MoneyCalculator.itemSubtotal(ChargeType.AREA, 1, null, 100, 85000));
    }

    @Test
    public void itemSubtotalAreaSemAlturaLancaErro() {
        assertThrows(IllegalArgumentException.class, () -> MoneyCalculator.itemSubtotal(ChargeType.AREA, 1, 100, null, 85000));
    }

    @Test
    public void descontoValorFixoValido() {
        long resultado = MoneyCalculator.discount(20000, DiscountType.AMOUNT, 5000);
        assertEquals(5000L, resultado);
    }

    @Test
    public void descontoValorFixoIgualAoSubtotalEPermitido() {
        long resultado = MoneyCalculator.discount(20000, DiscountType.AMOUNT, 20000);
        assertEquals(20000L, resultado);
    }

    @Test
    public void descontoZeroNaoMudaNada() {
        assertEquals(0L, MoneyCalculator.discount(20000, DiscountType.PERCENT, 0));
        assertEquals(0L, MoneyCalculator.discount(20000, DiscountType.AMOUNT, 0));
    }

    @Test
    public void descontoPercentualCemPorCentoIgualAoSubtotal() {
        long resultado = MoneyCalculator.discount(20000, DiscountType.PERCENT, 10000);
        assertEquals(20000L, resultado);
    }

    @Test
    public void descontoPercentualAcimaDeCemLancaErro() {
        BusinessException exception = assertThrows(BusinessException.class, () -> MoneyCalculator.discount(20000, DiscountType.PERCENT, 10001));
        assertEquals(ErrorCode.DISCOUNT_PERCENT_OVER_100, exception.getErrorCode());
    }

    @Test
    public void descontoNegativoLancaErro() {
        BusinessException exception = assertThrows(BusinessException.class, () -> MoneyCalculator.discount(20000, DiscountType.AMOUNT, -1));
        assertEquals(ErrorCode.DISCOUNT_NEGATIVE, exception.getErrorCode());
    }

    @Test
    public void totalSemDescontoEIgualAoSubtotal() {
        long resultado = MoneyCalculator.total(20000, 0);
        assertEquals(20000L, resultado);
    }

    @Test
    public void totalComDescontoMaiorQueSubtotalLancaErro() {
        assertThrows(IllegalArgumentException.class, () -> MoneyCalculator.total(20000, 20001));
    }
}