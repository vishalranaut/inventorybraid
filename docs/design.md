# Inventory

## Goal

Reconcile expiring inventory holds using fencing generations.

## Decision

Replay a time-ordered stock history with unique request IDs and per-order fencing generations. A priority queue expires old reservations before each command. Stale expiry entries cannot release a replacement hold. Record rejected transitions without changing the stock balance.

## Constraints

A single-SKU deterministic model. Concurrent callers must serialize commands in a durable journal first. Time is integer-valued and expiration wins at an exact boundary.

## Verification

Expire and replace a reservation, then attempt to use an earlier generation. Inspect availability after rejected commands. Run [the checks](../src/test/java/dev/ranaut/EngineTest.java) with `bash verify.sh`. The optional `bash benchmark.sh` measures the full verification cycle, including tool startup and compilation where applicable.
