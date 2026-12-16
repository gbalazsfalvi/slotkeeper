# What a reservation can become

A slot is a particular room and start time. A reservation is one attempt to own it. Release allows a new reservation to use the slot while preserving the original reservation’s history.

![The arrows show business transitions. A repeated request can return a view without adding an arrow.](figures/states.svg)

## Preconditions and consequences

| Transition | Required observation | Durable consequence |
| --- | --- | --- |
| Create | Future aligned start, enabled room, live authority and spare capacity | New HELD reservation and current assignment |
| Confirm | Owner, effective HELD state and daily allowance | CONFIRMED with a retained confirmation timestamp |
| Cancel | Owner and live hold or confirmed reservation | CANCELLED and conditional release of this assignment |
| Expire | An unconfirmed hold at or beyond its deadline | EXPIRED and release, possibly materialised later |

An already cancelled reservation tolerates another owner cancellation. A confirmation followed by cancellation still consumes that day’s confirmation allowance. A successful replay reads the current state, so an earlier create request can later return CANCELLED.

> Counterexample · Equating “there is a reservation row” with “the slot is occupied” would keep every cancelled slot permanently unavailable. Use the assignment and effective status together.

---

[Reservation.java](../../core/src/main/java/io/github/gbalazsfalvi/slotkeeper/core/reservation/Reservation.java) · [BookingPolicy.java](../../core/src/main/java/io/github/gbalazsfalvi/slotkeeper/core/reservation/BookingPolicy.java) · [ReservationServiceTest.java](../../core/src/test/java/io/github/gbalazsfalvi/slotkeeper/core/reservation/ReservationServiceTest.java)
