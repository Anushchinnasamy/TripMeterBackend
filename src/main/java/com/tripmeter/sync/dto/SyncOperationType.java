package com.tripmeter.sync.dto;

/**
 * The offline-queueable write operations this endpoint accepts. Deliberately
 * limited to the high-frequency, field-logged entries (shifts, fuel/charge
 * entries, one-off expenses) that already share the identical
 * idempotent-on-clientUuid create pattern this batch relies on. Vehicles,
 * loans, and documents are lower-frequency, more deliberate actions (bank
 * details, camera uploads) typically made online, so they're not included -
 * revisit if a future phase shows a real offline need for them.
 */
public enum SyncOperationType {
    SHIFT_CREATE,
    FUEL_ENTRY_CREATE,
    CHARGE_ENTRY_CREATE,
    EXPENSE_CREATE
}
