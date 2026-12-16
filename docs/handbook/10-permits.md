# One intent, two commits

The issuer can approve an attempt without being able to reserve a room. The receiver can write a reservation without holding the private signing key. A grant and its redemption have deliberately different rollback boundaries.

![The independent grant commits before the receiver begins its booking decision.](figures/permit.svg)

## Exactly what the signature binds

The issuer fixes the issuer, audience and `slotkeeper.hold-admission.v1` profile. Claims bind the actor, workspace, CREATE_HOLD operation, room, normalised start and SHA-384 digest of the retry key. Issue time, expiry and nonce delimit the authority. The compact JWS is limited to 8,192 bytes.

The receiver checks the fixed ML-DSA-65 profile and typed binding outside booking locks. Inside the transaction it rechecks membership and permit lifetime. The unique issuer and nonce redemption commits alongside the reservation, assignment, receipt and event. A collision rolls back those effects.

> Cryptographic scope · The permit signature uses a post-quantum algorithm. The internal channel uses pinned mutual TLS. No result here establishes post-quantum protection for the full transport or for stored data.

---

[GrantIssuer.java](../../issuer/src/main/java/io/github/gbalazsfalvi/slotkeeper/issuer/GrantIssuer.java) · [PermitCodec.java](../../admission-protocol/src/main/java/io/github/gbalazsfalvi/slotkeeper/permit/PermitCodec.java) · [HoldPermit.java](../../core/src/main/java/io/github/gbalazsfalvi/slotkeeper/core/admission/HoldPermit.java) · [PqcSecurityRehearsalTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/http/PqcSecurityRehearsalTest.java)
