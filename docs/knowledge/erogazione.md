# Erogazione

Code paths:
- `frontend/src/app/features/dispensing` (screen `/erogazione/:id`)
- `backend/src/main/java/com/medifarma/dispensing` (dispensing API: `POST /api/prescriptions/{id}/dispense`, `GET /api/prescriptions/{id}/dispensings`)

The Erogazione screen hands a prescription out from stock: the user presses EROGA on an issued (`EMESSA`) prescription and the backend picks the lots. `DispensingService` takes the packs lot by lot in FEFO order (first expired, first out), skipping expired and empty lots, and is all or nothing: if a drug has too few packs, no lot is touched and the request fails with a `stock:` conflict. The dispensing is saved with its lines (drug, lot, packs) and the prescription moves to dispensed.

**Key files**:
- `backend/src/main/java/com/medifarma/dispensing/DispensingService.java`: lot selection (FEFO, expired lots excluded), stock decrement, prescription status change
- `backend/src/main/java/com/medifarma/dispensing/DispensingController.java`: REST endpoints under `/api/prescriptions/{id}`
- `backend/src/main/java/com/medifarma/dispensing/Dispensing.java`, `DispensedLine.java`, `DispensingRepository.java`, `DispensingView.java`: the stored dispensing and its view
- `backend/src/main/java/com/medifarma/stock/Lot.java`: `isExpiredOn(day)` and `take(packs)`, used by the dispensing (stock component)
- `frontend/src/app/features/dispensing/dispensing.component.ts`: the Erogazione page (route `/erogazione/:id`, EROGA button)
- `frontend/src/app/features/dispensing/dispensing-api.service.ts`: HTTP calls to the dispensing backend
- `backend/src/test/java/com/medifarma/dispensing/DispensingServiceTest.java`: unit tests of the lot selection

**People who know it**: Valentina Rinaldi (FAR-5, FAR-6, FAR-7: backend), Simone Galli (FAR-5, FAR-16: Erogazione page)

## Known issues

### FAR-6: Erogazione dispensed an expired lot
- **Type**: bug
- **Resolved**: 2026-05-12 by Valentina Rinaldi (commit 1b4b2ed; ticket closed 2026-11-07)
- **Symptom**: on the Erogazione screen, Metformina for a ward patient (Medicina 2) was handed out from lot L-MF2601, which had expired on 31/10; the nurse noticed the expiry date on the box. No error was shown: the dispensing succeeded with the expired lot.
- **Search terms**: `Erogazione`, `/erogazione`, `EROGA`, `L-MF2601`, `Metformina`, `FEFO`, `expired lot dispensed`, `expired drug handed out`, `lotto scaduto erogato`, `farmaco scaduto`, `lotto scaduto`, `scadenza`, `dispensing uses expired stock`
- **Root cause**: FEFO sorted all lots of the drug by expiry date (`findByAicOrderByExpiryAscIdAsc`) and only filtered out empty lots, so an expired lot with stock left was always first in line and was dispensed. **Confirmed**: commit 1b4b2ed ("FEFO sorted all lots by expiry, so the expired metformin lot L-MF2601 was handed out first") and the resolver's comment on the ticket by Valentina Rinaldi ("FEFO took the lots in expiry order, expired ones first").
- **Fix**: `DispensingService.dispense` now filters out lots with `!l.isExpiredOn(today)` before taking packs, and the class Javadoc states that expired lots are never used (`backend/src/main/java/com/medifarma/dispensing/DispensingService.java`, commit 1b4b2ed). New test `DispensingServiceTest.neverUsesAnExpiredLot`. `Lot.isExpiredOn` is `expiry.isBefore(day)`, so a lot is still usable on its expiry day and excluded from the day after.
- **How to verify**: run `DispensingServiceTest.neverUsesAnExpiredLot` (2 packs of Metformina come from lot L-MF2604 and L-MF2601 keeps its 6 packs). In the app: with an expired lot and a valid lot of the same drug in Magazzino, press EROGA on `/erogazione/<id>`: the dispensing line shows the valid lot, and the expired lot's quantity is unchanged. If only expired lots are left, the dispensing fails with `stock: not enough packs of …`.
- **Prevent recurrence**: the unit test above. Assumed (not in the ticket or commit): expired lots stay in stock and are only skipped, so they still need to be removed from Magazzino by hand; FAR-18 added a view of lots expiring within 60 days.
- **Related**: FAR-5 (introduced dispensing in FEFO order, commit a8ec9b8), FAR-7 (dispensing made all or nothing, commit 405cba0, same method), FAR-18 (Magazzino: lots expiring within 60 days)
