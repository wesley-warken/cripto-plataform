package com.cryptostocks.shared.port;

import com.cryptostocks.shared.domain.OwnerId;
import java.util.function.Supplier;

public interface OwnerContextPort {

    /**
     * Retorna o OwnerId vinculado ao ScopedValue da requisição/job atual.
     * Fase 1: DEFAULT_INSTANCE_OWNER (00000000-0000-0000-0000-000000000001).
     * Fase 2: UUID extraído do Principal/JWT OAuth2/OIDC sem alterar chamadores.
     */
    OwnerId currentOwner();

    /**
     * Executa uma operação sob um OwnerId explícito (usado por filtros HTTP e jobs assíncronos).
     */
    <T> T runAs(OwnerId ownerId, Supplier<T> action);
}
