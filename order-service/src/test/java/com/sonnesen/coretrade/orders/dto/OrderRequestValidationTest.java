package com.sonnesen.coretrade.orders.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.sonnesen.coretrade.orders.domain.OrderStatus;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * total_amount é NUMERIC(12,2): acima de 10 dígitos inteiros o Postgres recusa com "numeric field
 * overflow" (DataIntegrityViolationException, sem handler: 500) e com mais de 2 casas decimais
 * arredonda em silêncio (1.005 vira 1.01). A validação do request precisa barrar os dois com 400.
 */
class OrderRequestValidationTest {

    private static final BigDecimal MAIOR_VALOR_ACEITO = new BigDecimal("9999999999.99");
    private static final BigDecimal ACIMA_DO_LIMITE = new BigDecimal("100000000000");
    private static final BigDecimal TRES_CASAS = new BigDecimal("1.005");

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void create_deveAceitarMaiorValorQueCabeNaColuna() {
        assertTrue(validator.validate(create(MAIOR_VALOR_ACEITO)).isEmpty());
    }

    @Test
    void create_deveRejeitarValorQueEstouraNumeric12_2() {
        assertFalse(validator.validate(create(ACIMA_DO_LIMITE)).isEmpty());
    }

    @Test
    void create_deveRejeitarMaisDeDuasCasasDecimais() {
        assertFalse(validator.validate(create(TRES_CASAS)).isEmpty());
    }

    @Test
    void update_deveAceitarMaiorValorQueCabeNaColuna() {
        assertTrue(validator.validate(update(MAIOR_VALOR_ACEITO)).isEmpty());
    }

    @Test
    void update_deveRejeitarValorQueEstouraNumeric12_2() {
        assertFalse(validator.validate(update(ACIMA_DO_LIMITE)).isEmpty());
    }

    @Test
    void update_deveRejeitarMaisDeDuasCasasDecimais() {
        assertFalse(validator.validate(update(TRES_CASAS)).isEmpty());
    }

    private static CreateOrderRequest create(BigDecimal totalAmount) {
        return new CreateOrderRequest("customer-1", "pedido", totalAmount);
    }

    private static UpdateOrderRequest update(BigDecimal totalAmount) {
        return new UpdateOrderRequest("pedido", totalAmount, OrderStatus.PENDING);
    }
}
