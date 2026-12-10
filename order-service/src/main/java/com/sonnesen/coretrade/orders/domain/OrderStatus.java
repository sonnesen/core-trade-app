package com.sonnesen.coretrade.orders.domain;

/**
 * Ciclo de vida do pedido: PENDING -> CONFIRMED -> CANCELLED, podendo cancelar direto de PENDING.
 * CANCELLED é final.
 */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    CANCELLED;

    /**
     * Indica se um pedido neste status aceita ser atualizado para {@code target}. Manter o mesmo
     * status é permitido, exceto em pedido cancelado; descrição e valor só mudam em PENDING
     * (regra aplicada em OrderService#update).
     */
    public boolean canTransitionTo(OrderStatus target) {
        return switch (this) {
            case PENDING -> true;
            case CONFIRMED -> target == CONFIRMED || target == CANCELLED;
            case CANCELLED -> false;
        };
    }
}
