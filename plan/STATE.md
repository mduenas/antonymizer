---
stage: alpha
reviewed_at: 2026-10-26
milestone:
  title: Android targetSdk 36 release
  target: 2026-07-31
  done_when: Android build with targetSdk 36 is live on the Play production track
---

## Next steps

- [ ] DUE-84: Android: add UMP consent (GDPR) before ads <!-- proposed -->
- [ ] DUE-85: Android: clear ads_removed when Remove Ads is refunded <!-- proposed -->

## Notes

Seeded by adopt-state on 2026-07-28 — stage inferred from deploy target compose,docker.

**Play Store** — checked 2026-10-26

- Listing: **Antonymizer** `com.markduenas.antonymizer`
- Production: not readable. The service account returned package not found.
- Repo: billing 8.0.0 and targetSdk 36 on main, versionCode 2. Deploy script and keystore are present.
