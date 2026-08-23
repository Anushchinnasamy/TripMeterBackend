package com.tripmeter.document;

import java.util.UUID;

/**
 * The single door {@code rider}'s account-deletion flow uses to remove every
 * document a rider uploaded - both the stored file and the DB row - without
 * importing {@link RiderDocument} or {@code StorageService} directly. Same
 * cross-feature pattern as {@code expense.EmiExpenseRecorder}, just for a
 * write instead of a read.
 */
public interface RiderDocumentPurger {

    /** Deletes every document this rider has (storage object first, then the row) and returns how many were removed. */
    int purgeAllForRider(UUID riderId);
}
