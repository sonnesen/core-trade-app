package com.sonnesen.coretrade.orders.exception;

// Erro de validação da requisição de criação/atualização do pedido (customerId inexistente ou
// cliente desabilitado) - não é "recurso não encontrado" do pedido em si, por isso mapeia pra
// 400, não 404 (ver GlobalExceptionHandler).
public class InvalidCustomerException extends RuntimeException {

    public InvalidCustomerException(String message) {
        super(message);
    }
}
