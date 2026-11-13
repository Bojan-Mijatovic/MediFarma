# Knowledge base

Resolved tickets, their root causes and their fixes, one file per component. Search here (or run `/analyze-ticket`) before investigating a new problem: it may have happened before.

## Components

| Component | Description |
|---|---|
| [Controlli (rene, interazioni)](controlli-rene-interazioni.md) | Safety checks of a prescription: drug interactions and renal dose rules, shown in the Nuova prescrizione warnings panel (`POST /api/safety/check`) |
| [Erogazione](erogazione.md) | Dispensing a prescription from stock, lot by lot in FEFO order (`/erogazione/:id`, `POST /api/prescriptions/{id}/dispense`) |
| [Prescrizioni](prescrizioni.md) | Prescrizioni list and Nuova prescrizione form (`/prescrizioni`, `/prescrizioni/nuova`), prescription status and cancellation (`POST /api/prescriptions/{id}/cancel`) |

## Documented tickets

- FAR-17: A dispensed prescription can be cancelled ([Prescrizioni](prescrizioni.md#far-17-a-dispensed-prescription-can-be-cancelled), 2026-10-06)
- FAR-16: Double click on EROGA dispenses twice ([Erogazione](erogazione.md#far-16-double-click-on-eroga-dispenses-twice), 2026-09-22)
- FAR-15: Errore 500 in Nuova prescrizione without a creatinine ([Controlli (rene, interazioni)](controlli-rene-interazioni.md#far-15-errore-500-in-nuova-prescrizione-without-a-creatinine), 2026-09-02)
- FAR-13: Renal warnings for women with normal kidneys ([Controlli (rene, interazioni)](controlli-rene-interazioni.md#far-13-renal-warnings-for-women-with-normal-kidneys), 2026-08-18)
- FAR-12: Warning of a removed drug stays, EMETTI disabled ([Prescrizioni](prescrizioni.md#far-12-warning-of-a-removed-drug-stays-emetti-disabled), 2026-08-05)
- FAR-10: Interaction warfarin + ibuprofene not reported ([Controlli (rene, interazioni)](controlli-rene-interazioni.md#far-10-interaction-warfarin--ibuprofene-not-reported), 2026-06-30)
- FAR-8: Rimuovi in Nuova prescrizione removes another drug ([Prescrizioni](prescrizioni.md#far-8-rimuovi-in-nuova-prescrizione-removes-another-drug), 2026-06-03)
- FAR-7: Prescription marked dispensed with only part of the packs ([Erogazione](erogazione.md#far-7-prescription-marked-dispensed-with-only-part-of-the-packs), 2026-05-26)
- FAR-6: Erogazione dispensed an expired lot ([Erogazione](erogazione.md#far-6-erogazione-dispensed-an-expired-lot), 2026-05-12)
- FAR-4: Prescrizioni list shows dates month first ([Prescrizioni](prescrizioni.md#far-4-prescrizioni-list-shows-dates-month-first), 2026-04-15)
