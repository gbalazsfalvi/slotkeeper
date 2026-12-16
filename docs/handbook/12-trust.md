# A map of trust and failure

A useful trust boundary has an owner, a narrow capability and an observable rejection. “Internal” describes placement. It does not by itself establish identity.

| Boundary | Authoritative check | Failure or residual risk |
| --- | --- | --- |
| Browser to receiver | Session, CSRF, current membership and typed input | A known object ID confers no ownership. A foreign object is concealed. |
| Receiver to issuer | Pinned mutual TLS and an allowed caller identity | A health identity cannot request grants. Transport failure blocks fresh issuance. |
| Issuer to database | Dedicated ledger role and restricted clock function | No general booking writes. A compromised signer would still be a serious incident. |
| Receiver to database | Transactional guards, scoped assignments and one-use redemption | All writers must preserve the same locking protocol. |
| Analytics worker | Scoped pseudonym, canonical snapshot check and separate database role | Activity remains linkable within a workspace. Protect the viewer. |
| Training fixture | Independent artifact and separate Docker network | Intentionally unsafe teaching code stays outside normal deployments. |

## Data handling

Keep session cookies, CSRF values, keys, request bodies and signed permits out of reports. Record bounded error codes and allowlisted observations. The local Kafka viewer can read multiple synthetic workspaces and has no independent user login. Read-only mode restricts UI actions. It supplies no broker authorisation boundary.

> Deployment boundary · Loopback limits remote reachability. It leaves local users and host processes in the trust model. The reference omits production key custody, high availability and an external identity provider.

---

[THREAT MODEL.md](../../docs/THREAT_MODEL.md) · [SecurityConfiguration.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/security/SecurityConfiguration.java) · [CallerPinFilter.java](../../issuer/src/main/java/io/github/gbalazsfalvi/slotkeeper/issuer/CallerPinFilter.java) · [HttpSecurityTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/http/HttpSecurityTest.java)
