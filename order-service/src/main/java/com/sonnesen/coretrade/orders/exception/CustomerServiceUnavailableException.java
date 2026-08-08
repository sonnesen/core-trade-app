package com.sonnesen.coretrade.orders.exception;

// customer-service fora do ar, timeout, ou erro 5xx ao validar o cliente - distinto de
// InvalidCustomerException (que significa "o cliente não existe/está desabilitado", uma
// resposta válida do customer-service). Mapeia pra 503, não 400.
public class CustomerServiceUnavailableException extends RuntimeException {

    public CustomerServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
